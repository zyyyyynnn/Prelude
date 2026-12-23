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
    lower === 'containerfile' ||
    /^(?:dockerfile|containerfile)(?:[._-][a-z0-9]+)*$/.test(lower) ||
    lower.endsWith('.dockerfile') ||
    lower.endsWith('.containerfile')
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
      let stat
      try {
        stat = fs.statSync(full)
      } catch {
        if (isDockerfileName(entry.name)) {
          throw new Error(`broken symlink where a Dockerfile was expected: ${relative}`)
        }
        continue
      }
      if (stat.isDirectory()) {
        if (skippedNames.has(entry.name) || skippedPaths.has(relative)) continue
        walk(full)
      } else if (isDockerfileName(entry.name)) {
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

const argumentOptions = [
  ['a', 'host-architecture'],
  ['P', 'build-profiles'],
  ['S', 'snapshot'],
  ['c', 'config-file'],
  ['o', 'option'],
  ['t', 'target-release'],
  [null, 'default-release'],
  [null, 'dpkg-option'],
]
const argumentShorts = new Set(argumentOptions.map(([short]) => short).filter(Boolean))
const argumentLongs = new Set(argumentOptions.map(([, long]) => long))

function isDigestPinned(ref) {
  return /@sha256:[0-9a-f]{64}$/.test(ref)
}

function normalizeToken(token) {
  return token.replace(/^[\[("']+/, '').replace(/["',)\]]+$/, '')
}

function isOnlyUpgradeToken(token) {
  if (token === '--only-upgrade') return true
  const match = token.match(/^--only-upgrade=(.*)$/)
  return Boolean(match) && !/^(?:false|0|no|off)$/i.test(match[1])
}

function optionArgumentCount(tokens, index) {
  const token = normalizeToken(tokens[index])
  if (token.startsWith('--')) {
    if (token.includes('=')) return 0
    const name = token.slice(2)
    if (argumentLongs.has(name)) return 1
    const matches = [...argumentLongs].filter((long) => long.startsWith(name))
    return matches.length === 1 ? 1 : 0
  }
  if (/^-[a-zA-Z]+$/.test(token)) {
    const chars = token.slice(1)
    for (let i = 0; i < chars.length; i += 1) {
      if (argumentShorts.has(chars[i])) return i === chars.length - 1 ? 1 : 0
    }
  }
  return 0
}

function verifyAptSegment(segment, name) {
  const tokens = segment.split(/\s+/).filter(Boolean)
  const start = tokens.findIndex((token) => {
    const base = normalizeToken(token).split('/').pop()
    return base === 'apt' || base === 'apt-get'
  })
  if (start < 0) return
  let index = start + 1
  let subcommand
  let onlyUpgrade = false
  while (index < tokens.length) {
    const token = normalizeToken(tokens[index])
    if (token.startsWith('#')) return
    if (isOnlyUpgradeToken(token)) {
      onlyUpgrade = true
      index += 1
      continue
    }
    if (token.startsWith('-')) {
      index += 1 + optionArgumentCount(tokens, index)
      continue
    }
    subcommand = normalizeToken(token)
    index += 1
    break
  }
  if (subcommand !== 'install') return
  if (onlyUpgrade) {
    throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
  }
  while (index < tokens.length) {
    const token = normalizeToken(tokens[index])
    if (token.startsWith('#')) return
    if (isOnlyUpgradeToken(token)) {
      throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
    }
    if (token.startsWith('-')) {
      index += 1 + optionArgumentCount(tokens, index)
      continue
    }
    if (/^\d*>>?$/.test(token) || token === '<' || token === '&>') {
      index += 2
      continue
    }
    if (token.startsWith('<') || token.startsWith('&>') || /^\d*>/.test(token)) {
      index += 1
      continue
    }
    const raw = token.includes('>') ? token.split('>')[0] : token
    if (raw === '') {
      index += 1
      continue
    }
    const pkg = normalizeToken(raw)
    if (pkg.startsWith('#')) return
    if ((pkg.startsWith('./') || pkg.startsWith('/')) && pkg.endsWith('.deb')) {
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
    const checkStageRef = (target, kind) => {
      const ref = target.replace(/^["']|["']$/g, '')
      const isStage = stages.has(ref.toLowerCase()) || /^\d+$/.test(ref)
      if (!isStage && !isDigestPinned(ref)) {
        throw new Error(`${name}: ${kind} image "${ref}" must be pinned by sha256 digest`)
      }
    }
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
      for (const ref of trimmed.matchAll(/--from(?:=|\s+)([^\s]+)/gi)) checkStageRef(ref[1], 'COPY --from')
      for (const ref of trimmed.matchAll(/--mount(?:=|\s+)([^\s]+)/gi)) {
        const mountFrom = ref[1].match(/(?:^|,)from=([^\s,]+)/i)
        if (mountFrom) checkStageRef(mountFrom[1], 'RUN --mount from')
      }
      for (const segment of trimmed.split(/&&|\|\||;|\|/)) verifyAptSegment(segment, name)
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  verifyImagePins(loadDockerfiles(fileURLToPath(new URL('../', import.meta.url))))
  console.log('Runtime image pins: PASS')
}
