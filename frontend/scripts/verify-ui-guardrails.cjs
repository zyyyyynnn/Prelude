#!/usr/bin/env node
'use strict'

const fs = require('node:fs')
const path = require('node:path')
const {
  UTILITY_NAME,
  declaredUtilities,
  utilityFamily,
  functionalUtilityFamilies,
} = require('./utility-names.cjs')

const root = path.resolve(__dirname, '..')
const sourceRoot = path.join(root, 'src')
const violations = []

function walk(directory) {
  return fs.readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    const target = path.join(directory, entry.name)
    return entry.isDirectory() ? walk(target) : [target]
  })
}

for (const file of walk(sourceRoot).filter((item) => /\.(ts|tsx)$/.test(item))) {
  const source = fs.readFileSync(file, 'utf8')
  const relative = path.relative(root, file).replaceAll('\\', '/')
  const rules = [
    [/<[a-z][^>]*\btitle\s*=/, 'native title tooltip'],
    [/window\.confirm\s*\(/, 'native confirm dialog'],
    [/(?:#[0-9a-f]{3,8}|rgba?\(|hsla?\()/i, 'hard-coded color'],
    [/transition-all/, 'transition-all'],
  ]
  for (const [pattern, label] of rules) {
    if (pattern.test(source)) violations.push(`${relative}: ${label}`)
  }
}

const singleOwnerRules = [
  {
    owner: 'src/shared/ui/empty-state.tsx',
    pattern: /className="[^"]*\bempty-state\b/,
    label: 'the empty/loading/error state belongs to shared/ui/empty-state',
  },
  {
    owner: 'src/shared/styles/index.css',
    pattern: /max-w-\(--layout-lead-max-inline-size\)/,
    label: 'the lead measure is the `type-lead` role, not a per-page width',
  },
  {
    owner: 'src/shared/ui/file-input.tsx',
    pattern: /type="file"/,
    label: 'a file picker goes through shared/ui/file-input, which clears the selection',
  },
  {
    owner: 'src/shared/ui/panel.tsx',
    pattern: /border-t border-border pt-md/,
    label: 'a panel sub-section band goes through the Panel owner SubSection',
  },
  {
    owner: 'src/features/report/report-sections.tsx',
    pattern: /border-t border-border py-lg/,
    label: 'a report section band goes through ReportSection',
  },
  {
    owner: 'src/shared/styles/index.css',
    pattern: /bg-surface-muted p-(sm|md|lg|xl)/,
    label: 'an inset card is the `inset-card` utility, not a fill plus a radius plus a padding',
  },
  {
    owner: 'src/features/interview/session-list.tsx',
    pattern: /mx-sm text-xs font-semibold tracking-label/,
    label: 'a session group caption goes through SessionGroupLabel',
  },
]
for (const { owner, pattern, label } of singleOwnerRules) {
  for (const file of walk(sourceRoot).filter((item) => /\.(ts|tsx)$/.test(item))) {
    const relative = path.relative(root, file).replaceAll('\\', '/')
    if (relative === owner) continue
    if (pattern.test(fs.readFileSync(file, 'utf8')))
      violations.push(`${relative}: ${label} (${owner})`)
  }
}

const CLASS_ATTRIBUTE = /className="([^"]*)"|className=\{`([^`]*)`\}|className=\{"([^"]*)"\}/g
const MERGE_CALL = /\b(?:cn|clsx)\(/g

function checkSharedUiNoComposedUtilityNames(relative, source) {
  if (!relative.replaceAll('\\', '/').includes('src/shared/ui/')) return
  for (const match of source.matchAll(MERGE_CALL)) {
    const args = readCallArguments(source, match.index + match[0].length - 1)
    if (args === null) continue
    if (!args.includes('${')) continue
    if (args.includes('ui-button--')) continue
    violations.push(
      `${relative}: composed class name in cn() — BEM may interpolate, a Tailwind utility may not; write the literal`,
    )
  }
}

function readCallArguments(source, open) {
  let depth = 0
  let quote = null
  for (let index = open; index < source.length; index += 1) {
    const character = source[index]
    if (quote) {
      if (character === '\\') index += 1
      else if (character === quote) quote = null
      continue
    }
    if (character === "'" || character === '"' || character === '`') quote = character
    else if (character === '(') depth += 1
    else if (character === ')' && (depth -= 1) === 0) return source.slice(open + 1, index)
  }
  return null
}

function classPositions(source) {
  const chunks = []
  for (const match of source.matchAll(CLASS_ATTRIBUTE)) {
    for (const chunk of [match[1], match[2], match[3]]) if (chunk) chunks.push(chunk)
  }
  for (const match of source.matchAll(MERGE_CALL)) {
    const args = readCallArguments(source, match.index + match[0].length - 1)
    if (args !== null) chunks.push(args)
  }
  return chunks
}

const MIN_RECIPE_RUN = 3
const sheetForRecipes = fs.readFileSync(
  path.join(sourceRoot, 'shared', 'styles', 'index.css'),
  'utf8',
)
const designSystemNames = new Set()
for (const name of declaredUtilities(sheetForRecipes)) designSystemNames.add(utilityFamily(name))
for (const match of sheetForRecipes.matchAll(/^\.([a-z][-\w]*)\s*[,{]/gm))
  designSystemNames.add(match[1])
for (const match of sheetForRecipes.matchAll(/--([a-z][a-z0-9-]*):/g))
  designSystemNames.add(`(${match[1]})`)

const RECIPE_TOKEN = /[a-z][a-z0-9_-]*(?:[!:/][a-z0-9_-]+)*(?:\([^)]*\))?/gi
const namesDesignSystem = (token) =>
  /^bg-(?!transparent)/.test(token) ||
  /^text-text-/.test(token) ||
  /^border-border$/.test(token) ||
  /^(?:rounded|shadow|elevated|ring|outline)-/.test(token) ||
  designSystemNames.has(token)

const duplicatedRecipeExceptions = []

const recipesByRun = new Map()
for (const file of walk(sourceRoot).filter((item) => /\.(ts|tsx)$/.test(item))) {
  const relative = path.relative(root, file).replaceAll('\\', '/')
  if (relative.startsWith('src/shared/styles/')) continue
  const source = fs.readFileSync(file, 'utf8')
  const runs = new Set()
  for (const chunk of classPositions(source)) {
    const tokens = chunk.match(RECIPE_TOKEN) || []
    for (let start = 0; start + MIN_RECIPE_RUN <= tokens.length; start++) {
      const run = tokens.slice(start, start + MIN_RECIPE_RUN)
      if (!run.some(namesDesignSystem)) continue
      runs.add(run.join(' '))
    }
  }
  for (const run of runs) {
    if (!recipesByRun.has(run)) recipesByRun.set(run, new Set())
    recipesByRun.get(run).add(relative)
  }
}

const longestRunByPair = new Map()
for (const [run, files] of recipesByRun) {
  if (files.size < 2) continue
  for (const left of files) {
    for (const right of files) {
      if (left >= right) continue
      const key = `${left}\u0000${right}`
      const previous = longestRunByPair.get(key)
      if (!previous || run.split(' ').length > previous.split(' ').length)
        longestRunByPair.set(key, run)
    }
  }
}
let registeredExceptions = 0
for (const [key, run] of [...longestRunByPair].sort()) {
  const [left, right] = key.split('\u0000')
  const exception = duplicatedRecipeExceptions.find(
    (entry) => entry.run === run && entry.files.includes(left) && entry.files.includes(right),
  )
  if (exception) {
    registeredExceptions += 1
    continue
  }
  violations.push(
    `${left} + ${right}: duplicated recipe "${run}" — promote it to one owner, or register it in duplicatedRecipeExceptions with a reason`,
  )
}

for (const entry of duplicatedRecipeExceptions) {
  const files = recipesByRun.get(entry.run)
  if (files?.has(entry.files[0]) && files?.has(entry.files[1])) continue
  violations.push(
    `duplicatedRecipeExceptions: "${entry.run}" between ${entry.files.join(' and ')} is gone — drop the entry`,
  )
}

for (const file of walk(sourceRoot).filter((item) => /\.(ts|tsx)$/.test(item))) {
  const relative = path.relative(root, file).replaceAll('\\', '/')
  if (relative === 'src/shared/ui/positioning.ts') continue
  for (const match of fs.readFileSync(file, 'utf8').matchAll(/sideOffset=\{([^}]*)\}/g)) {
    if (!/^OVERLAY_OFFSET\.[a-z]+$/.test(match[1].trim()))
      violations.push(
        `${relative}: sideOffset must read from OVERLAY_OFFSET, got "${match[1].trim()}"`,
      )
  }
}

for (const file of walk(sourceRoot).filter((item) => /\.(ts|tsx)$/.test(item))) {
  const relative = path.relative(root, file).replaceAll('\\', '/')
  checkSharedUiNoComposedUtilityNames(relative, fs.readFileSync(file, 'utf8'))
}

const internalClassPattern = /\b((?:ui-[a-z-]+|workspace-header)__[a-z-]+)/g

const declaredCss = fs.readFileSync(path.join(sourceRoot, 'shared', 'styles', 'index.css'), 'utf8')
const ownedFamilies = [
  ...declaredCss.matchAll(
    new RegExp(`\\/\\*\\s*@internal\\s+(\\S+)\\s*\\*\\/\\s*\\n@utility\\s+(${UTILITY_NAME})`, 'g'),
  ),
].map((match) => ({ owner: match[1], base: utilityFamily(match[2]) }))
const classTokens = (source) => {
  const found = new Set()
  for (const chunk of classPositions(source)) {
    for (const token of chunk.split(/[\s,'"`]+/)) if (token) found.add(token)
  }
  return found
}

for (const file of walk(sourceRoot).filter((item) => /\.(ts|tsx)$/.test(item))) {
  const relative = path.relative(root, file).replaceAll('\\', '/')
  if (relative.startsWith('src/shared/styles/')) continue
  const source = fs.readFileSync(file, 'utf8')
  if (!relative.startsWith('src/shared/ui/')) {
    const leaked = [...new Set([...source.matchAll(internalClassPattern)].map((match) => match[1]))]
    for (const name of leaked)
      violations.push(`${relative}: writes ${name}, a shared/ui internal class`)
  }
  if (relative === 'src/shared/styles/index.css') continue
  for (const { owner, base } of ownedFamilies) {
    if (relative === owner) continue
    const written = [...classTokens(source)].filter(
      (token) => token === base || token.startsWith(`${base}-`),
    )
    for (const name of written)
      violations.push(
        `${relative}: writes ${name}, declared @internal to ${owner} — go through its props instead`,
      )
  }
}

for (const file of [
  path.join(root, 'index.html'),
  ...walk(sourceRoot).filter((item) => /\.(css|ts|tsx)$/.test(item)),
]) {
  const source = fs.readFileSync(file, 'utf8')
  if (!/fonts\.(?:googleapis|gstatic)\.com/i.test(source)) continue
  const relative = path.relative(root, file).replaceAll('\\', '/')
  violations.push(`${relative}: remote font dependency`)
}

const overlays = fs.readFileSync(path.join(sourceRoot, 'shared', 'ui', 'overlay.tsx'), 'utf8')
if (!overlays.includes('Tooltip.Provider') && !overlays.includes('Tooltip.Root')) {
  violations.push('shared/ui/overlay.tsx: Base UI tooltip primitive is required')
}

const stylesheets = walk(sourceRoot).filter((item) => item.endsWith('.css'))
for (const file of stylesheets) {
  const relative = path.relative(root, file).replaceAll('\\', '/')
  if (relative !== 'src/shared/styles/index.css' && relative !== 'src/app/styles.css') {
    violations.push(
      `${relative}: feature CSS file is not allowed, register an @utility in index.css`,
    )
    continue
  }
  const source = fs.readFileSync(file, 'utf8')
  source.split('\n').forEach((line, index) => {
    if (
      /^import\s+['"]\.\/.+\.css['"]/.test(line) ||
      /@import\s+['"]\.{1,2}\/.*features.*\.css/.test(line)
    ) {
      violations.push(`${relative}:${index + 1}: stylesheet imported from a feature owner`)
    }
  })
  if (relative !== 'src/shared/styles/index.css') continue
  const code = source.replace(/\/\*[\s\S]*?\*\//g, (comment) => comment.replace(/[^\n]/g, ' '))
  const browserChrome = new Map()
  const BROWSER_CHROME_SELECTORS = new Set([
    'input:-webkit-autofill, input:-webkit-autofill:hover, input:-webkit-autofill:focus, textarea:-webkit-autofill, textarea:-webkit-autofill:hover, textarea:-webkit-autofill:focus',
    "input[type='password']",
    "input[type='password']::-ms-reveal, input[type='password']::-ms-clear",
    "input[type='password']::-webkit-credentials-auto-fill-button",
  ])
  for (const match of source.matchAll(/\/\*\s*browser-chrome:\s*([^]*?)\*\/\s*([^{}]+)\{/g)) {
    const selector = match[2].replace(/\s+/g, ' ').trim()
    browserChrome.set(selector, {
      line: source.slice(0, match.index).split('\n').length,
      reason: match[1].trim(),
      used: false,
    })
    if (!BROWSER_CHROME_SELECTORS.has(selector)) {
      violations.push(
        `${relative}: browser-chrome selector "${selector}" is not in the locked registry — register the new selector or restore the old one`,
      )
    }
  }
  const elementName = (part) => {
    const bare = part
      .replace(/\[[^\]]*\]/g, '')
      .replace(/::?[a-z-]+(\([^)]*\))?/gi, '')
      .trim()
    return /^[a-z][a-z0-9]*$/i.test(bare) ? bare : null
  }
  const stylesheet = { selector: '', declared: false, nested: false }
  const stack = [stylesheet]
  let line = 1
  let pending = ''
  let ruleLine = 1
  const flushPending = () => {
    pending = ''
    ruleLine = line
  }
  for (const character of code) {
    if (character === '\n') {
      line += 1
      pending += ' '
      continue
    }
    if (character === ';') {
      stack[stack.length - 1].declared = true
      flushPending()
      continue
    }
    if (character === '{') {
      stack.push({ selector: pending.trim(), line: ruleLine, declared: false, nested: false })
      flushPending()
      continue
    }
    if (character === '}') {
      const block = stack.pop()
      stack[stack.length - 1].nested = true
      const enclosed = stack.some(
        (frame) => frame.selector.startsWith('@layer') || frame.selector.startsWith('@keyframes'),
      )
      if (block.selector && !block.declared && !block.nested) {
        violations.push(`${relative}:${block.line}: empty rule ${block.selector}`)
      }
      if (!block.selector.startsWith('@') && !enclosed) {
        const selector = block.selector.replace(/\s+/g, ' ').trim()
        const exempt = browserChrome.get(selector)
        const elements = [...new Set(selector.split(',').map(elementName).filter(Boolean))]
        if (exempt && elements.length) exempt.used = true
        for (const element of exempt ? [] : elements) {
          violations.push(
            `${relative}:${block.line}: unlayered element selector "${element}" — move it into @layer base`,
          )
        }
      }
      flushPending()
      continue
    }
    pending += character
  }
  for (const [selector, entry] of browserChrome) {
    if (entry.used) continue
    violations.push(
      `${relative}:${entry.line}: browser-chrome exemption on "${selector}" no longer covers an unlayered element selector — drop the marker (${entry.reason})`,
    )
  }
}

const indexCss = stylesheets
  .filter((file) => file.endsWith(path.join('shared', 'styles', 'index.css')))
  .map((file) => fs.readFileSync(file, 'utf8'))
  .join('\n')
const consumers = walk(sourceRoot)
  .filter((item) => /\.(tsx|ts)$/.test(item))
  .map((item) => fs.readFileSync(item, 'utf8'))
  .join('\n')

const runtimeComposedFamilies = [/^ui-button--/]
const escapeForToken = (value) => value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
const usesClassToken = (name) =>
  new RegExp(`(?:[^\\w-]|^)${escapeForToken(name)}(?:[^\\w-]|$)`).test(consumers)

const registered = new Set(declaredUtilities(indexCss).map(utilityFamily))
const declaredClasses = new Set()
for (const match of indexCss.matchAll(/^\.([a-z][-\w]*)\s*[,{]/gm)) declaredClasses.add(match[1])
for (const name of declaredClasses) {
  if (registered.has(name)) continue
  if (runtimeComposedFamilies.some((pattern) => pattern.test(name))) continue
  if (usesClassToken(name)) continue
  violations.push(`src/shared/styles/index.css: .${name} has no consumer`)
}

for (const prefix of functionalUtilityFamilies(indexCss)) {
  if (!new RegExp(`${prefix}-(?:[a-z][a-z0-9]*|\\d+)\\b`).test(consumers)) {
    violations.push(
      `src/shared/styles/index.css: @utility ${prefix}-* has no literal call site — Tailwind cannot emit a class name built at runtime`,
    )
  }
}

if (violations.length) {
  console.error(`UI guardrails: FAIL (${violations.length})`)
  for (const violation of violations) console.error(`  ${violation}`)
  process.exit(1)
}
console.log(
  registeredExceptions
    ? `UI guardrails: PASS (${registeredExceptions} duplicated recipe(s) registered as exceptions, each naming its promotion target)`
    : 'UI guardrails: PASS',
)
