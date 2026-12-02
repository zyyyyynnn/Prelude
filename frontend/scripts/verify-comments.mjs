import { parseSync } from 'oxc-parser'
import { createHash } from 'node:crypto'
import { readdirSync, readFileSync, statSync } from 'node:fs'
import { extname, join, relative } from 'node:path'
import { fileURLToPath } from 'node:url'

const repoRoot = fileURLToPath(new URL('../..', import.meta.url)).replace(/[\\/]$/, '')
const suppressionPattern =
  /@ts-(?:ignore|expect-error|check|nocheck)|eslint-disable|oxlint-disable|biome-ignore|reference\s+types/

function walk(directory, extensions, files = []) {
  for (const name of readdirSync(directory).sort()) {
    const path = join(directory, name)
    if (statSync(path).isDirectory()) walk(path, extensions, files)
    else if (extensions.includes(extname(name))) files.push(path)
  }
  return files
}

function walkConfig(directory, files = []) {
  const skipped = new Set([
    '.git',
    'node_modules',
    'dist',
    'output',
    'target',
    'build',
    'test-results',
    'playwright-report',
  ])
  for (const name of readdirSync(directory).sort()) {
    if (skipped.has(name)) continue
    const path = join(directory, name)
    if (statSync(path).isDirectory()) walkConfig(path, files)
    else if (
      ['.yml', '.yaml', '.html', '.bat', '.cmd'].includes(extname(name)) ||
      (name.startsWith('.env') && name !== '.env')
    ) {
      files.push(path)
    }
  }
  return files
}

function hash(text) {
  return createHash('sha256').update(text).digest('hex')
}

function normalize(text) {
  return text.replace(/\s+/g, ' ').trim()
}

function tsComments(source, file) {
  const result = parseSync(file, source)
  if (result.errors.length) throw new Error(`${file}: ${result.errors.map(String).join('; ')}`)
  const comments = result.comments
    .map((comment) => ({
      start: comment.start,
      end: comment.end,
      startLine: source.slice(0, comment.start).split('\n').length,
      endLine: source.slice(0, comment.end).split('\n').length,
      kind: comment.type,
      text: comment.value,
    }))
    .sort((a, b) => a.start - b.start)
  const merged = []
  for (const current of comments) {
    const previous = merged.at(-1)
    if (
      previous &&
      previous.kind === 'Line' &&
      current.kind === 'Line' &&
      current.startLine === previous.endLine + 1 &&
      source.slice(previous.end, current.start).trim() === ''
    ) {
      previous.end = current.end
      previous.endLine = current.endLine
      previous.text += '\n' + current.text
    } else {
      merged.push({ ...current })
    }
  }
  return merged.map((comment) => {
    const text = normalize(comment.text)
    return {
      kind:
        source.startsWith('#!') && comment.startLine === 1
          ? 'shebang'
          : suppressionPattern.test(text)
            ? 'suppression'
            : comment.kind === 'Line'
              ? 'line'
              : /^\s*\*/.test(comment.text)
                ? 'doc'
                : 'block',
      text,
    }
  })
}

function cssComments(source) {
  const comments = []
  let index = 0
  while (index < source.length) {
    if (source.startsWith('/*', index)) {
      const end = source.indexOf('*/', index + 2)
      if (end === -1) throw new Error('unterminated CSS block comment')
      comments.push({ kind: 'block', text: normalize(source.slice(index + 2, end)) })
      index = end + 2
    } else if (["'", '"'].includes(source[index])) {
      const quote = source[index++]
      while (index < source.length) {
        if (source[index] === '\\') index += 2
        else if (source[index] === quote) {
          index++
          break
        } else index++
      }
    } else index++
  }
  return comments
}

function yamlComments(source) {
  const comments = []
  const lines = source.split(/\r?\n/)
  let blockIndent = null
  for (const line of lines) {
    const indent = line.match(/^\s*/)[0].length
    if (blockIndent !== null) {
      if (!line.trim() || indent > blockIndent) continue
      blockIndent = null
    }
    const trimmed = line.trim()
    if (/^[|>][-+0-9]*$/.test(trimmed.split(/\s+#/)[0].split(':').at(-1)?.trim() ?? '')) {
      blockIndent = indent
      continue
    }
    const hash = line.search(/(^|\s)#/)
    if (hash !== -1)
      comments.push({ kind: 'line', text: normalize(line.slice(hash).replace(/^#/, '')) })
  }
  return comments
}

function envComments(source) {
  return source
    .split(/\r?\n/)
    .filter((line) => /^\s*#/.test(line))
    .map((line) => ({ kind: 'line', text: normalize(line.replace(/^\s*#/, '')) }))
}

function htmlComments(source) {
  const comments = []
  for (const match of source.matchAll(/<!--([\s\S]*?)-->/g)) {
    comments.push({ kind: 'block', text: normalize(match[1]) })
  }
  return comments
}

function batComments(source) {
  return source
    .split(/\r?\n/)
    .filter((line) => /^\s*(?:@?rem\b|::)/i.test(line))
    .map((line) => ({ kind: 'line', text: normalize(line.replace(/^\s*(?:@?rem\b|::)/i, '')) }))
}

export function auditComments(comments, file, allowed, observed) {
  const violations = []
  for (const comment of comments) {
    if (/\b(TODO|FIXME|XXX|HACK)\b/.test(comment.text)) {
      violations.push(`${file}: forbidden comment marker: ${comment.text}`)
      continue
    }
    const key = `${file}\t${comment.kind}\t${hash(comment.text)}`
    const entry = allowed.get(key)
    if (!entry) {
      violations.push(`${file}: comment has no policy exception: ${comment.text}`)
      continue
    }
    if (!(entry.exception >= 1 && entry.exception <= 5) || !entry.proof?.trim()) {
      violations.push(`${file}: invalid comment-policy proof`)
    }
    observed.add(key)
  }
  return violations
}

export function auditRepository(root = repoRoot) {
  const policy = JSON.parse(readFileSync(join(root, 'comment-policy.json'), 'utf8'))
  const allowed = new Map(
    policy.allowed
      .filter((entry) => !entry.file.endsWith('.java') && !entry.file.endsWith('.sql'))
      .map((entry) => [`${entry.file}\t${entry.kind}\t${entry.text_hash}`, entry]),
  )
  const observed = new Set()
  const violations = []
  const codeRoots = [
    join(root, 'frontend/src'),
    join(root, 'frontend/tests'),
    join(root, 'frontend/scripts'),
    join(root, 'scripts'),
  ]
  const codeFiles = codeRoots.flatMap((directory) =>
    walk(directory, ['.ts', '.tsx', '.js', '.jsx', '.cjs', '.mjs']),
  )
  for (const name of readdirSync(join(root, 'frontend')).sort()) {
    const path = join(root, 'frontend', name)
    if (statSync(path).isFile() && ['.ts', '.js', '.cjs', '.mjs'].includes(extname(name))) {
      codeFiles.push(path)
    }
  }
  for (const file of codeFiles.sort()) {
    const relativeFile = relative(root, file).replaceAll('\\', '/')
    violations.push(
      ...auditComments(
        tsComments(readFileSync(file, 'utf8'), file),
        relativeFile,
        allowed,
        observed,
      ),
    )
  }
  for (const file of walk(join(root, 'frontend/src'), ['.css'])) {
    const relativeFile = relative(root, file).replaceAll('\\', '/')
    violations.push(
      ...auditComments(cssComments(readFileSync(file, 'utf8')), relativeFile, allowed, observed),
    )
  }
  for (const file of walkConfig(root)) {
    const relativeFile = relative(root, file).replaceAll('\\', '/')
    const name = file.split(/[\\/]/).at(-1)
    const source = readFileSync(file, 'utf8')
    const comments = name.startsWith('.env')
      ? envComments(source)
      : ['.yml', '.yaml'].includes(extname(name))
        ? yamlComments(source)
        : extname(name) === '.html'
          ? htmlComments(source)
          : batComments(source)
    violations.push(
      ...auditComments(
        comments.map((comment) => ({
          ...comment,
          kind: comment.text.includes('yaml-language-server') ? 'suppression' : comment.kind,
        })),
        relativeFile,
        allowed,
        observed,
      ),
    )
  }
  for (const key of allowed.keys())
    if (!observed.has(key)) violations.push(`stale policy entry ${key}`)
  return violations
}

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const violations = auditRepository()
  if (violations.length) {
    console.error('Comment policy: FAIL')
    for (const violation of violations) console.error(`  - ${violation}`)
    process.exit(1)
  }
  console.log('Comment policy: PASS')
}
