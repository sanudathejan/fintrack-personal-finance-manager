import { spawn, spawnSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { readdir, readFile, stat } from 'node:fs/promises'
import { createConnection } from 'node:net'
import { fileURLToPath } from 'node:url'
import { join } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'

const root = fileURLToPath(new URL('../../', import.meta.url))
const frontend = join(root, 'frontend')
const jar = join(root, 'backend', 'target', 'fintrack-0.0.1-SNAPSHOT.jar')
const vite = join(frontend, 'node_modules', 'vite', 'bin', 'vite.js')
const playwright = join(frontend, 'node_modules', '@playwright', 'test', 'cli.js')
const backendPort = 8080
const frontendPort = 5173
const apiOrigin = 'http://localhost:' + backendPort
const frontendOrigin = 'http://localhost:' + frontendPort
const database = 'fintrack_qa_' + randomBytes(8).toString('hex')
const isQaDatabase = /^fintrack_qa_[0-9a-f]{16}$/.test(database)
const children = new Set()
let allocated = false

function sql(statement) {
  const result = spawnSync('docker', ['exec', '-i', 'fintrack-db', 'sh', '-c',
    'PGPASSWORD="$POSTGRES_PASSWORD" exec psql -XAtq -v ON_ERROR_STOP=1 -h 127.0.0.1 -U "$POSTGRES_USER" -d postgres'],
  { input: statement + '\n', encoding: 'utf8', timeout: 15_000, windowsHide: true })
  if (result.status !== 0) throw new Error('Could not provision or remove the isolated PostgreSQL test database.')
}

function launch(command, args, env, { output = 'inherit', cwd = frontend } = {}) {
  const child = spawn(command, args, { cwd, env, stdio: output === 'inherit' ? 'inherit' : 'ignore', windowsHide: true })
  const closed = new Promise((resolve) => {
    child.once('error', () => resolve(1))
    child.once('close', (code) => resolve(code ?? 1))
  }).finally(() => children.delete(child))
  children.add(child)
  return { child, closed }
}

function portInUse(port) {
  return new Promise((resolve) => {
    const socket = createConnection({ host: 'localhost', port })
    const finish = (connected) => { socket.destroy(); resolve(connected) }
    socket.once('connect', () => finish(true))
    socket.once('error', () => finish(false))
    socket.setTimeout(2000, () => finish(false))
  })
}

async function waitFor(url, process) {
  for (let attempt = 0; attempt < 150; attempt += 1) {
    if (process.child.exitCode !== null || process.child.signalCode !== null) break
    try {
      const response = await fetch(url, { signal: AbortSignal.timeout(1000) })
      if (response.ok) return
    } catch {
      // The process may still be starting.
    }
    await delay(300)
  }
  throw new Error('Timed out waiting for ' + url)
}

async function run() {
  await stat(jar)
  const source = process.env.DB_URL ?? ''
  if (!isQaDatabase || !/^jdbc:postgresql:\/\/(?:localhost|127\.0\.0\.1):5433\/fintrack$/.test(source)) {
    throw new Error('Use the existing local FinTrack PostgreSQL configuration on port 5433.')
  }
  if (await portInUse(backendPort) || await portInUse(frontendPort)) {
    throw new Error('Ports 8080 and 5173 must be free for the isolated browser test.')
  }
  const frontendEnv = { ...process.env, VITE_API_BASE_URL: apiOrigin + '/api/v1' }
  for (const name of Object.keys(frontendEnv)) {
    if (/^(DB_|POSTGRES_|JWT_)/.test(name)) delete frontendEnv[name]
  }
  const build = launch(process.execPath, [vite, 'build'], frontendEnv)
  if (await build.closed !== 0) throw new Error('The browser verification build failed.')

  sql('CREATE DATABASE ' + database)
  allocated = true
  const signingKey = randomBytes(32).toString('base64')
  const jdbcUrl = source.replace(/\/fintrack$/, '/' + database)
  const backendEnv = {
    ...process.env, DB_URL: jdbcUrl, SPRING_DATASOURCE_URL: jdbcUrl, SPRING_FLYWAY_URL: jdbcUrl, JWT_SECRET: signingKey,
    SPRING_FLYWAY_USER: process.env.DB_USER, SPRING_FLYWAY_PASSWORD: process.env.DB_PASSWORD,
    SPRING_PROFILES_ACTIVE: 'local', CORS_ALLOWED_ORIGINS: frontendOrigin, SERVER_PORT: String(backendPort),
  }
  const assets = join(frontend, 'dist', 'assets')
  const secrets = [signingKey, process.env.JWT_SECRET, process.env.DB_PASSWORD].filter((value) => value && value.length >= 8)
  for (const asset of await readdir(assets)) {
    if (!/\.(?:js|css)$/.test(asset)) continue
    const contents = await readFile(join(assets, asset), 'utf8')
    if (secrets.some((secret) => contents.includes(secret))) throw new Error('A server-only value appeared in the frontend build.')
  }

  const java = process.env.JAVA_HOME
    ? join(process.env.JAVA_HOME, 'bin', process.platform === 'win32' ? 'java.exe' : 'java')
    : 'java'
  const backend = launch(java, ['-jar', jar], backendEnv, { output: 'ignore', cwd: root })
  const preview = launch(process.execPath, [vite, 'preview', '--host', 'localhost', '--port', String(frontendPort), '--strictPort'], frontendEnv, { output: 'ignore' })
  await Promise.all([waitFor(apiOrigin + '/actuator/health', backend), waitFor(frontendOrigin, preview)])
  const tests = launch(process.execPath, [playwright, 'test', ...process.argv.slice(2)], frontendEnv)
  const deadline = setTimeout(() => tests.child.kill(), 210_000)
  try {
    return await tests.closed
  } finally {
    clearTimeout(deadline)
  }
}

function cleanup() {
  for (const child of children) child.kill()
  if (allocated && isQaDatabase) {
    sql('DROP DATABASE ' + database + ' WITH (FORCE)')
    allocated = false
  }
}

for (const [signal, code] of [['SIGINT', 130], ['SIGTERM', 143]]) {
  process.once(signal, () => {
    try {
      cleanup()
    } finally {
      process.exit(code)
    }
  })
}

try {
  process.exitCode = await run()
} catch (error) {
  console.error(error.message)
  process.exitCode = 1
} finally {
  cleanup()
}
