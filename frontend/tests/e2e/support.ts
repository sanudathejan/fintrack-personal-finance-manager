import { expect } from '@playwright/test'
import type { APIRequestContext, Page } from '@playwright/test'
import { randomUUID } from 'node:crypto'

export const apiBase = 'http://localhost:8080/api/v1'
export const period = { from: '2025-02-01', to: '2025-03-01' }

export function fixture(name: string) {
  return { fullName: name, email: randomUUID() + '@fintrack-qa.example.test', password: ' synthetic QA passphrase 2025 ' }
}

export type Fixture = ReturnType<typeof fixture>

export async function apiIdentity(request: APIRequestContext, identity: Fixture) {
  const headers = { Connection: 'close' }
  const registered = await request.post(apiBase + '/auth/register', { data: identity, headers })
  expect(registered.status()).toBe(201)
  const login = await request.post(apiBase + '/auth/login', { data: { email: identity.email, password: identity.password }, headers })
  expect(login.status()).toBe(200)
  const { accessToken } = await login.json() as { accessToken: string }
  return { Authorization: 'Bearer ' + accessToken }
}

export async function signIn(page: Page, identity: Fixture) {
  if (new URL(page.url()).pathname !== '/login') await page.goto('/login')
  await page.getByLabel('Email', { exact: true }).fill(identity.email)
  await page.getByLabel('Password', { exact: true }).fill(identity.password)
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page).toHaveURL(/\/dashboard$/)
}

export async function openWorkspace(page: Page, name: string) {
  const navigation = page.getByRole('button', { name: 'Open navigation' })
  if (await navigation.isVisible()) {
    await navigation.click()
    await page.getByRole('dialog', { name: 'Navigation' }).getByRole('link', { name, exact: true }).click()
  } else {
    await page.getByRole('navigation', { name: 'Workspace' }).getByRole('link', { name, exact: true }).click()
  }
  await expect(page.getByRole('heading', { name, exact: true, level: 1 })).toBeVisible()
}

export async function setRange(page: Page) {
  await page.getByLabel('From date').fill(period.from)
  await page.getByLabel('Before date').fill(period.to)
}

export async function selectOption(page: Page, label: string, option: string) {
  await page.getByRole('dialog').getByLabel(label, { exact: true }).selectOption({ label: option })
}
