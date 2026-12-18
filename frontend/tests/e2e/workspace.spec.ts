import { expect, test } from '@playwright/test'
import { readFile } from 'node:fs/promises'
import { apiBase, apiIdentity, fixture, openWorkspace, period, selectOption, setRange, signIn } from './support'

test('completes the owner financial workflow and verifies independent users', async ({ page, request }, testInfo) => {
  await page.setViewportSize({ width: 1440, height: 900 })
  const browserErrors: string[] = []
  const unexpectedFailures: string[] = []
  page.on('pageerror', (error) => browserErrors.push(error.name))
  page.on('console', (message) => { if (message.type() === 'error' && !message.text().startsWith('Failed to load resource')) browserErrors.push(message.type()) })
  page.on('response', (response) => {
    if (response.url().startsWith(apiBase) && response.status() >= 400) {
      unexpectedFailures.push(new URL(response.url()).pathname + ' ' + response.status())
    }
  })
  const owner = fixture('QA Ledger Owner')
  const outsider = fixture('QA Other Owner')

  await page.goto('/dashboard')
  await expect(page).toHaveURL(/\/login$/)
  await page.getByRole('link', { name: 'Create an account' }).click()
  await page.getByLabel('Full name').fill(owner.fullName)
  await page.getByLabel('Email', { exact: true }).fill(owner.email)
  await page.getByLabel('Password', { exact: true }).fill(owner.password)
  const registering = page.waitForResponse((response) => response.url() === apiBase + '/auth/register')
  await page.getByRole('button', { name: 'Create account', exact: true }).click()
  const registration = await registering
  expect(registration.status()).toBe(201)
  expect(Object.keys(await registration.json()).sort()).toEqual(['createdAt', 'currency', 'email', 'fullName', 'id', 'theme'])
  await expect(page).toHaveURL(/\/login$/)

  const loginResponse = page.waitForResponse((response) => response.url() === apiBase + '/auth/login' && response.request().method() === 'POST')
  await signIn(page, owner)
  const signedIn = await loginResponse
  expect(signedIn.headers()['cache-control']).toContain('no-store')
  expect(signedIn.headers()['set-cookie']).toBeUndefined()
  const { accessToken } = await signedIn.json() as { accessToken: string }
  const ownerHeaders = { Authorization: 'Bearer ' + accessToken }
  const otherHeaders = await apiIdentity(request, outsider)
  expect(await page.evaluate(() => ({ local: localStorage.length, session: sessionStorage.length, cookies: document.cookie })))
    .toEqual({ local: 0, session: 0, cookies: '' })

  await openWorkspace(page, 'Accounts')
  await page.getByRole('button', { name: 'Add account' }).click()
  await page.getByLabel('Account name').fill('QA wallet')
  await page.getByLabel('Opening balance').fill('100.10')
  await page.getByRole('button', { name: 'Create account', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'QA wallet' })).toBeVisible()
  const accounts = await request.get(apiBase + '/accounts', { headers: ownerHeaders })
  const [{ id: accountId }] = await accounts.json() as { id: string }[]
  const deniedAccount = await request.get(apiBase + '/accounts/' + accountId, { headers: otherHeaders })
  expect(deniedAccount.status()).toBe(404)
  expect(await deniedAccount.text()).not.toContain('QA wallet')

  await openWorkspace(page, 'Categories')
  await page.getByRole('button', { name: 'Add category' }).click()
  await page.getByLabel('Category name').fill('QA food')
  await page.getByRole('button', { name: 'Emerald', exact: true }).click()
  await page.getByLabel('Icon', { exact: true }).selectOption('utensils')
  await page.getByRole('button', { name: 'Create category', exact: true }).click()
  await expect(page.getByText('QA food', { exact: true })).toBeVisible()

  await openWorkspace(page, 'Transactions')
  for (const data of [
    { type: 'Income', category: 'Salary', amount: '25.00', text: 'QA income' },
    { type: 'Expense', category: 'QA food', amount: '12.35', text: '=QA meal' },
    { type: 'Expense', category: 'QA food', amount: '0.01', text: 'QA disposable' },
  ]) {
    await page.getByRole('button', { name: 'Add transaction' }).click()
    await selectOption(page, 'Transaction type', data.type)
    await selectOption(page, 'Account', 'QA wallet')
    await selectOption(page, 'Category', data.category)
    await page.getByLabel('Amount', { exact: true }).fill(data.amount)
    await page.getByLabel('Date', { exact: true }).fill('2025-02-15')
    await page.getByLabel('Description (optional)').fill(data.text)
    await page.getByRole('button', { name: 'Create transaction', exact: true }).click()
    await expect(page.getByRole('row', { name: new RegExp(data.text) })).toBeVisible()
  }

  await page.getByRole('button', { name: 'Edit transaction =QA meal', exact: true }).click()
  await page.getByLabel('Amount', { exact: true }).fill('12.25')
  await page.getByRole('button', { name: 'Save transaction', exact: true }).click()
  await expect(page.getByRole('row', { name: /=QA meal/ })).toContainText('12.25')
  await page.getByRole('button', { name: 'Delete transaction QA disposable', exact: true }).click()
  await page.getByRole('dialog').getByRole('button', { name: 'Delete', exact: true }).click()
  await expect(page.getByRole('row', { name: /QA disposable/ })).toHaveCount(0)
  await page.getByLabel('Search descriptions').fill('QA meal')
  await page.getByLabel('Account filter').selectOption(accountId)
  await page.getByRole('button', { name: 'Apply filters' }).click()
  await expect(page.getByRole('row', { name: /=QA meal/ })).toBeVisible()
  await expect(page.getByRole('row', { name: /QA income/ })).toHaveCount(0)

  await openWorkspace(page, 'Accounts')
  await expect(page.getByRole('main')).toContainText('112.85')
  const categories = await request.get(apiBase + '/categories', { headers: ownerHeaders })
  const category = (await categories.json() as { id: string; name: string }[]).find(({ name }) => name === 'QA food')
  expect(category).toBeDefined()
  const invalidMoney = await request.post(apiBase + '/transactions', {
    headers: ownerHeaders, data: { accountId, categoryId: category!.id, type: 'EXPENSE', amount: '0.001', transactionDate: '2025-02-15' },
  })
  expect(invalidMoney.status()).toBe(400)
  expect(await invalidMoney.text()).not.toContain('0.001')
  const foreignList = await request.get(apiBase + '/transactions', { headers: otherHeaders })
  expect(await foreignList.json()).toMatchObject({ totalItems: 0 })
  const otherAccount = await request.post(apiBase + '/accounts', { headers: otherHeaders, data: { name: 'QA other wallet', type: 'CASH' } })
  expect(otherAccount.status()).toBe(201)
  const otherCategories = await request.get(apiBase + '/categories', { headers: otherHeaders })
  const otherSalary = (await otherCategories.json() as { id: string; name: string }[]).find(({ name }) => name === 'Salary')
  expect(otherSalary).toBeDefined()
  const otherTransaction = await request.post(apiBase + '/transactions', { headers: otherHeaders, data: {
    accountId: (await otherAccount.json() as { id: string }).id,
    categoryId: otherSalary!.id, type: 'INCOME', amount: '867.43', transactionDate: '2025-02-15', description: 'QA other income',
  } })
  expect(otherTransaction.status()).toBe(201)

  await openWorkspace(page, 'Budgets')
  await page.getByLabel('Budget month').fill('2025-02')
  await page.getByRole('button', { name: 'Add budget' }).click()
  await selectOption(page, 'Expense category', 'QA food')
  await page.getByLabel('Budget limit').fill('10.00')
  await page.getByRole('button', { name: 'Create budget', exact: true }).click()
  await expect(page.getByRole('main')).toContainText('Over budget')
  await expect(page.getByRole('progressbar')).toHaveAttribute('aria-valuetext', '122.50%')

  await openWorkspace(page, 'Savings goals')
  await page.getByRole('button', { name: 'Add goal' }).click()
  await page.getByLabel('Goal name').fill('QA reserve')
  await page.getByLabel('Target amount').fill('20.00')
  await page.getByRole('button', { name: 'Create goal', exact: true }).click()
  await page.getByRole('button', { name: 'Add contribution to QA reserve' }).click()
  await page.getByLabel('Contribution amount').fill('25.00')
  await page.getByLabel('Contribution date').fill('2025-02-19')
  await page.getByRole('button', { name: 'Record contribution', exact: true }).click()
  await expect(page.getByRole('region', { name: 'Contribution history' })).toContainText('25.00')
  await page.keyboard.press('Escape')
  await expect(page.getByRole('main')).toContainText('Completed')
  const balance = await request.get(apiBase + '/accounts/' + accountId, { headers: ownerHeaders })
  expect(await balance.json()).toMatchObject({ balance: '112.85' })

  await openWorkspace(page, 'Dashboard')
  await page.getByLabel('Reporting month').fill('2025-02')
  await expect(page.getByRole('main')).toContainText('112.85')
  await expect(page.getByRole('main')).toContainText('12.75')
  await openWorkspace(page, 'Analytics')
  await setRange(page)
  await page.getByRole('button', { name: 'Apply date range' }).click()
  await page.getByText('View exact monthly values').click()
  await expect(page.getByRole('row', { name: /February 2025/ })).toContainText('12.75')

  await openWorkspace(page, 'Reports')
  await setRange(page)
  for (const type of ['CSV', 'PDF']) {
    const downloading = page.waitForEvent('download')
    await page.getByRole('button', { name: 'Download ' + type }).click()
    const download = await downloading
    expect(download.suggestedFilename()).toBe('fintrack-2025-02-01-to-2025-02-28.' + type.toLowerCase())
    const destination = testInfo.outputPath('owner.' + type.toLowerCase())
    await download.saveAs(destination)
    const bytes = await readFile(destination)
    if (type === 'CSV') {
      expect(bytes.toString('utf8')).toContain("'=QA meal")
      expect(bytes.toString('utf8')).not.toContain('QA disposable')
      expect(bytes.toString('utf8')).not.toContain('QA other income')
    } else {
      expect(bytes.subarray(0, 5).toString()).toBe('%PDF-')
    }
  }
  const outsiderCsv = await request.get(apiBase + '/reports/csv', { params: period, headers: otherHeaders })
  const outsiderRows = await outsiderCsv.text()
  expect(outsiderRows).toContain('QA other income')
  expect(outsiderRows).not.toContain('QA meal')

  await openWorkspace(page, 'Settings')
  await page.getByLabel('Display name').fill('QA Updated Owner')
  await page.getByRole('button', { name: 'Save profile' }).click()
  await expect(page.getByRole('banner')).toContainText('QA Updated Owner')
  await page.getByLabel('Theme preference').selectOption('DARK')
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  await page.getByLabel('Theme preference').selectOption('LIGHT')
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'light')
  await page.getByLabel('Theme preference').selectOption('SYSTEM')
  await expect(page.locator('html')).not.toHaveAttribute('data-theme', /.+/)
  const profile = await request.get(apiBase + '/users/me', { headers: ownerHeaders })
  expect(await profile.json()).toMatchObject({ fullName: 'QA Updated Owner', theme: 'SYSTEM', currency: 'LKR' })
  await page.getByRole('main').getByRole('button', { name: 'Sign out' }).click()
  const signingOut = page.waitForResponse((response) => response.url() === apiBase + '/auth/logout' && response.request().method() === 'POST')
  await page.getByRole('dialog', { name: 'Sign out?' }).getByRole('button', { name: 'Sign out', exact: true }).click()
  await expect(page).toHaveURL(/\/login$/)
  expect((await signingOut).status()).toBe(204)
  await page.goto('/transactions')
  await expect(page).toHaveURL(/\/login$/)
  expect(browserErrors).toEqual([])
  expect(unexpectedFailures).toEqual([])
})
