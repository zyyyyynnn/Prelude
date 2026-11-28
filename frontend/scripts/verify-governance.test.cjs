'use strict'

const { test } = require('node:test')
const assert = require('node:assert/strict')
const { isGitHubMergeCommit, validateTitle } = require('./verify-governance.cjs')

test('accepts valid conventional commit titles', () => {
  const validTitles = [
    'feat(account): establish profile review and account controls',
    'fix(frontend): resolve cascade color collision on field error text',
    'arch(backend): tighten cross-module boundaries with named interfaces',
    'refactor(frontend): standardize className composition with cn',
    'test(jobs): assert registered scheduler tasks rather than annotation existence',
    'chore(governance): establish GitHub contribution templates',
    'build(frontend): restore the unified Vite+ toolchain',
    'ci(governance): enforce commit title and quality gates',
    'docs(setup): clarify docker container full integration commands',
    'security(platform): establish application security baseline',
  ]

  for (const title of validTitles) {
    const error = validateTitle(title)
    assert.equal(error, null, `Expected "${title}" to be valid, got error: ${error}`)
  }
})

test('rejects titles containing Chinese or non-ASCII characters', () => {
  const invalidTitles = [
    'feat(frontend): 落地界面链路与 RemixIcon 图标体系',
    'fix(frontend): 工具轨迹按上游 ToolChips 结构重做并对齐参考图',
    'test(jobs): 断言登记任务而非注解存在',
  ]

  for (const title of invalidTitles) {
    const error = validateTitle(title)
    assert.match(error, /ASCII/, `Expected "${title}" to fail with ASCII error`)
  }
})

test('rejects titles containing phase, wip, or process markers', () => {
  const invalidTitles = [
    'feat(account): wip implement profile review',
    'fix(ui): temp patch for button layout',
    'chore(backend): phase1 cleanup',
  ]

  for (const title of invalidTitles) {
    const error = validateTitle(title)
    assert.match(
      error,
      /phase, temp, or process markers/,
      `Expected "${title}" to fail with process error`,
    )
  }
})

test('rejects invalid types or malformed structures', () => {
  assert.match(validateTitle('update(frontend): something'), /invalid type/)
  assert.match(validateTitle('feat: missing scope'), /must match <type>\(<scope>\)/)
  assert.match(validateTitle('feat(account): UpperCaseStart'), /must start with a lowercase letter/)
  assert.match(validateTitle(''), /non-empty string/)
})

test('identifies only GitHub pull request merge commits', () => {
  assert.equal(
    isGitHubMergeCommit(
      'Merge 27efd2062e52d4c3dff4c388e318577e2a2fbb07 into 9212c09423f285916772547277ae91f7efec4c7f',
    ),
    true,
  )
  assert.equal(
    isGitHubMergeCommit('Merge pull request #92 from zyyyyynnn/fix/ci-governance-closeout'),
    true,
  )
  assert.equal(isGitHubMergeCommit("Merge branch 'main' into feature"), false)
  assert.equal(isGitHubMergeCommit('fix(ci): handle merge commit titles'), false)
})

test('refuses to pass when the base range cannot be resolved', () => {
  const { verifyCommits } = require('./verify-governance.cjs')
  /* A shallow checkout used to make this fall back to the last commit, so a branch of any
     length could pass on one subject. An unresolvable range is now itself the failure. */
  assert.match(
    verifyCommits('no-such-remote/no-such-branch').join('\n'),
    /cannot resolve no-such-remote\/no-such-branch/,
  )
})
