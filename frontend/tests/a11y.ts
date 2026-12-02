import AxeBuilder from '@axe-core/playwright'
import { expect, type Page } from '@playwright/test'

const TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']

export async function accessibilityViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(TAGS).analyze()
  return results.violations.map((violation) => ({
    impact: violation.impact,
    id: violation.id,
    nodes: violation.nodes.map((node) => `${node.target.join(' ')} — ${node.failureSummary}`),
  }))
}

export async function expectAccessible(page: Page, surface: string) {
  await expect(accessibilityViolations(page), surface).resolves.toEqual([])
}
