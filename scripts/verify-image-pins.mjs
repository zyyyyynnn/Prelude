import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const skippedPaths = new Set(['backend/target', 'frontend/node_modules', 'frontend/output', 'test-results'])
const skippedNames = new Set(['.codegraph', '.git', 'node_modules'])

function isDockerfileName(name) {
  const lower = name.toLowerCase()
  if (/\.(txt|md|json|ya?ml|lock)$/.test(lower)) return false
  return (
    lower === 'dockerfile' ||
    /^dockerfile[.-][a-z0-9]+$/.test(lower) ||
    lower.endsWith('.dockerfile')
  )
}

export function loadDockerfiles(root) {
  const found = []
  const visited = new Set()
  const walk = (directory) => {
    const real = fs.realpathSync(directory)
    if (visited.has(real)) return
    visited.add(real)
    for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
      const full = path.join(directory, entry.name)
      const relative = path.relative(root, full).split(path.sep).join('/')
      if (entry.isDirectory() || entry.isSymbolicLink()) {
        if (skippedNames.has(entry.name) || skippedPaths.has(relative)) continue
        if (fs.statSync(full).isDirectory()) walk(full)
        else if (isDockerfileName(entry.name)) found.push(full)
      } else if (entry.isFile() && isDockerfileName(entry.name)) {
        found.push(full)
      }
    }
  }
  walk(root)
  if (found.length === 0) throw new Error(`no Dockerfiles found under ${root}`)
  found.sort()
  return found.map((file) => ({
    name: path.relative(root, file).split(path.sep).join('/'),
    source: fs.readFileSync(file, 'utf8'),
  }))
}

const optionArguments = new Set([
  '-a',
  '--architecture',
  '-c',
  '--config-file',
  '--default-release',
  '--dpkg-option',
  '-o',
  '--option',
  '--profiles',
  '-t',
  '--target',
  '--target-release',
])
const shortOptionArguments = new Set(['a', 'c', 'o', 't'])

function isDigestPinned(ref) {
  return /@sha256:[0-9a-f]{64}$/.test(ref)
}

function consumeOption(tokens, index) {
  const token = tokens[index]
  if (!token.includes('=') && optionArguments.has(token)) return index + 1
  if (/^-[a-zA-Z]+$/.test(token) && token.length > 2) {
    const last = token[token.length - 1]
    if (shortOptionArguments.has(last)) return index + 1
  }
  return index
}

function aptSegmentPackages(segment, name) {
  const tokens = segment.split(/\s+/).filter(Boolean)
  let start = tokens.findIndex((token) => {
    const base = token.replace(/^.*\//, '').replace(/^["']|["']$/g, '')
    return base === 'apt' || base === 'apt-get'
  })
  if (start < 0) return
  let index = start + 1
  let subcommand
  while (index < tokens.length) {
    const token = tokens[index]
    if (token.startsWith('#')) return
    if (token === '--only-upgrade') {
      throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
    }
    if (token.startsWith('--only-upgrade=')) {
      const value = token.slice('--only-upgrade='.length)
      if (value !== 'false' && value !== '0') {
        throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
      }
      index += 1
      continue
    }
    if (token.startsWith('-')) {
      index = consumeOption(tokens, index) + 1
      continue
    }
    subcommand = token
    index += 1
    break
  }
  if (subcommand !== 'install') return
  while (index < tokens.length) {
    const token = tokens[index]
    if (token.startsWith('#')) return
    if (token === '--only-upgrade' || (token.startsWith('--only-upgrade=') && !/(?:=)(?:false|0)$/.test(token))) {
      throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
    }
    if (token.startsWith('-')) {
      index = consumeOption(tokens, index) + 1
      continue
    }
    if (/^\d*>>?$/.test(token) || /^\d*</.test(token)) {
      index += /^\d*>>?$/.test(token) ? 2 : 1
      continue
    }
    if (/^\d*>\S+$/.test(token) || token === '2>&1') {
      index += 1
      continue
    }
    const pkg = token.replace(/^["']|["']$/g, '')
    if (pkg.includes('/') || pkg.endsWith('.deb')) {
      index += 1
      continue
    }
    if (!/^[\w.+-]+(?::[\w-]+)?=[A-Za-z0-9][A-Za-z0-9.+:~_-]*$/.test(pkg)) {
      throw new Error(`${name}: apt package "${pkg}" must be pinned to an exact version`)
    }
    index += 1
  }
}

export function verifyImagePins(files) {
  if (files.length === 0) throw new Error('no Dockerfiles to verify')
  for (const { name, source } of files) {
    const stages = new Set()
    const lines = source
      .split(/\r?\n/)
      .filter((line) => !line.trim().startsWith('#'))
      .join('\n')
      .replace(/\\\n/g, '')
      .split(/\r?\n/)
    for (const line of lines) {
      const trimmed = line.trim()
      if (!trimmed) continue
      const from = trimmed.match(/^FROM\s+(?:--\S+\s+)*(\S+)(?:\s+AS\s+(\S+))?/i)
      if (from) {
        const image = from[1]
        const isStage = stages.has(image.toLowerCase())
        if (!isStage && image.toLowerCase() !== 'scratch' && !isDigestPinned(image)) {
          throw new Error(`${name}: base image "${image}" must be pinned by sha256 digest`)
        }
        if (from[2]) stages.add(from[2].toLowerCase())
        continue
      }
      for (const ref of trimmed.matchAll(/--from[=\s]([^\s]+)/gi)) {
        const target = ref[1]
        const isStage = stages.has(target.toLowerCase()) || /^\d+$/.test(target)
        if (!isStage && !isDigestPinned(target)) {
          throw new Error(`${name}: COPY --from image "${target}" must be pinned by sha256 digest`)
        }
      }
      for (const ref of trimmed.matchAll(/--mount=[^\s]*?from=([^\s,]+)/gi)) {
        const target = ref[1]
        const isStage = stages.has(target.toLowerCase()) || /^\d+$/.test(target)
        if (!isStage && !isDigestPinned(target)) {
          throw new Error(`${name}: RUN --mount from image "${target}" must be pinned by sha256 digest`)
        }
      }
      for (const segment of trimmed.split(/&&|\|\||;|\|/)) aptSegmentPackages(segment, name)
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  verifyImagePins(loadDockerfiles(fileURLToPath(new URL('../', import.meta.url))))
  console.log('Runtime image pins: PASS')
}
