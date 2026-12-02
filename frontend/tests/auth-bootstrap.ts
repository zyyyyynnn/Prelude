import type { Page } from '@playwright/test'

export async function installAnonymousSession(page: Page) {
  await page.route('**/api/auth/oauth/providers', async (route) => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ code: 200, message: 'ok', data: [] }),
    })
  })
  await page.route('**/api/auth/me', async (route) => {
    await route.fulfill({
      status: 401,
      contentType: 'application/problem+json',
      headers: { 'Set-Cookie': 'XSRF-TOKEN=anonymous-bootstrap; Path=/' },
      body: JSON.stringify({
        type: 'about:blank',
        title: 'authentication_required',
        status: 401,
        detail: '请先登录',
        code: 'authentication_required',
      }),
    })
  })
}
