import AxeBuilder from '@axe-core/playwright'
import { expect, test } from '@playwright/test'
import { apiBase, apiIdentity, fixture, openWorkspace, signIn } from './support'

test('checks authentication boundaries, CORS, CSRF scope and sanitized failures', async ({ request }) => {
  const headers = await apiIdentity(request, fixture('QA Security Owner'))
  const preflight = async (origin: string) => request.fetch(apiBase + '/accounts', {
    method: 'OPTIONS',
    headers: { Origin: origin, 'Access-Control-Request-Method': 'POST', 'Access-Control-Request-Headers': 'authorization,content-type' },
  })
  const allowed = await preflight('http://localhost:5173')
  expect(allowed.status()).toBe(200)
  expect(allowed.headers()['access-control-allow-origin']).toBe('http://localhost:5173')
  expect(allowed.headers()['access-control-allow-credentials']).toBeUndefined()
  const rejected = await preflight('https://unapproved.example.test')
  expect(rejected.status()).toBe(403)
  expect(rejected.headers()['access-control-allow-origin']).toBeUndefined()

  const sample = { name: 'QA unauthorized', type: 'CASH' }
  expect((await request.post(apiBase + '/accounts', { data: sample })).status()).toBe(401)
  expect((await request.get(apiBase + '/accounts', { headers: { Authorization: 'Bearer rejected-test-token' } })).status()).toBe(401)
  expect((await request.post('http://localhost:8080/unrecognized', { headers, data: sample })).status()).toBe(403)
  const malformed = await request.post(apiBase + '/accounts', { headers, data: { ...sample, type: 0 } })
  expect(malformed.status()).toBe(400)
  const error = await malformed.text()
  expect(error).not.toMatch(/rejected-test-token|stackTrace|passwordHash|QA unauthorized/)
  expect(malformed.headers()['content-type']).toContain('application/problem+json')
})

test('inspects five viewports, mobile dialog focus and accessible UI', async ({ page, request }, testInfo) => {
  const identity = fixture('QA Responsive Owner')
  const headers = await apiIdentity(request, identity)
  const created = await request.post(apiBase + '/accounts', {
    headers: { ...headers, Connection: 'close' },
    data: { name: 'QA maximum precision', type: 'SAVINGS', openingBalance: '99999999999999999.99' },
  })
  expect(created.status()).toBe(201)
  const viewportSizes = [[1440, 900], [1280, 800], [768, 1024], [390, 844], [320, 720]]
  const viewportOverflow = async () => page.locator('html').evaluate((html) => html.scrollWidth > html.clientWidth)
  const consoleErrors: string[] = []
  page.on('pageerror', (error) => consoleErrors.push(error.name))
  page.on('console', (message) => { if (message.type() === 'error') consoleErrors.push(message.type()) })

  await page.setViewportSize({ width: 320, height: 720 })
  await page.goto('/', { waitUntil: 'domcontentloaded' })
  await expect(page.getByRole('link', { name: 'Get started' })).toBeVisible()
  expect.soft(await viewportOverflow(), 'anonymous landing at 320×720').toBe(false)
  await page.screenshot({ path: testInfo.outputPath('landing-signed-out-320.png'), animations: 'disabled', timeout: 8000 })
  await page.setViewportSize({ width: 1440, height: 900 })
  await page.getByRole('link', { name: 'Sign in', exact: true }).click()
  await expect(page).toHaveURL(/\/login$/)
  await signIn(page, identity)
  for (const [width, height] of viewportSizes) {
    await page.setViewportSize({ width, height })
    for (const [route, heading] of [['/', 'Track smarter. Spend better.'], ['/dashboard', 'Dashboard'], ['/accounts', 'Accounts'],
      ['/transactions', 'Transactions'], ['/categories', 'Categories'], ['/budgets', 'Budgets'], ['/goals', 'Savings goals'],
      ['/analytics', 'Analytics'], ['/reports', 'Reports'], ['/settings', 'Settings']]) {
      if (route === '/') {
        const open = page.getByRole('button', { name: 'Open navigation' })
        if (await open.isVisible()) await open.click()
        await page.getByRole('link', { name: 'FinTrack home' }).click()
      }
      else if (route === '/dashboard') await page.getByRole('link', { name: 'Open your dashboard' }).click()
      else await openWorkspace(page, heading)
      await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
      await expect(page.getByRole('status').filter({ hasText: /Loading/ })).toHaveCount(0)
      expect.soft(await viewportOverflow(), route + ' at ' + width + '×' + height).toBe(false)
      if (route === '/accounts') {
        const amount = page.getByText(/99,999,999,999,999,999\.99/).first()
        await expect(amount).toBeVisible()
        expect.soft(await amount.evaluate((node) => node.scrollWidth <= node.clientWidth), 'large balance at ' + width).toBe(true)
      }
      if (['/', '/dashboard', '/accounts', '/transactions', '/reports'].includes(route)) {
        await page.screenshot({ path: testInfo.outputPath(route === '/' ? 'landing-' + width + '.png' : route.slice(1) + '-' + width + '.png'), animations: 'disabled', timeout: 8000 })
      }
    }
    if (width < 1024) {
      const open = page.getByRole('button', { name: 'Open navigation' })
      await open.click()
      const drawer = page.getByRole('dialog', { name: 'Navigation' })
      await expect(drawer.getByRole('button', { name: 'Close Navigation' })).toBeFocused()
      await page.keyboard.press('Escape')
      await expect(drawer).toHaveCount(0)
      await expect(open).toBeFocused()
    }
    if (width === 1440 || width === 320) {
      const scan = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze()
      expect.soft(scan.violations.map((item) => ({ id: item.id, nodes: item.nodes.map((node) => node.target) }))).toEqual([])
    }
  }
  await page.getByLabel('Theme preference').selectOption('DARK')
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  await openWorkspace(page, 'Accounts')
  await page.getByRole('button', { name: 'Add account' }).click()
  const dialog = page.getByRole('dialog', { name: 'New account' })
  await expect(dialog).toBeVisible()
  const scan = await new AxeBuilder({ page }).include('dialog[open]').withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze()
  expect.soft(scan.violations.map((item) => item.id)).toEqual([])
  await page.screenshot({ path: testInfo.outputPath('account-dialog-320-dark.png'), animations: 'disabled', timeout: 8000 })
  expect(consoleErrors).toEqual([])
})
