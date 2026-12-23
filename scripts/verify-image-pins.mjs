import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath, pathToFileURL } from 'node:url'

const skippedDirectories = new Set([
  '.codegraph',
  '.git',
  'build',
  'dist',
  'node_modules',
  'output',
  'target',
  'test-results',
])

export function loadDockerfiles(root) {
  const found = []
  const walk = (directory) => {
    for (const entry of fs.readdirSync(directory, { withFileTypes: true })) {
      if (entry.isDirectory()) {
        if (!skippedDirectories.has(entry.name)) walk(path.join(directory, entry.name))
      } else if (entry.name === 'Dockerfile' || entry.name.startsWith('Dockerfile.')) {
        found.push(path.join(directory, entry.name))
      }
    }
  }
  walk(root)
  found.sort()
  return found.map((file) => ({
    name: path.relative(root, file).split(path.sep).join('/'),
    source: fs.readFileSync(file, 'utf8'),
  }))
}

const optionArguments = new Set(['-t', '--target', '-o', '--option', '-c', '--config-file', '-a', '--architecture'])

function aptPackages(segment) {
  const tokens = segment.split(/\s+/).filter(Boolean)
  const packages = []
  for (let index = 0; index < tokens.length; index += 1) {
    const token = tokens[index]
    if (token.startsWith('-')) {
      if (!token.includes('=') && optionArguments.has(token)) index += 1
      continue
    }
    packages.push(token)
  }
  return packages
}

export function verifyImagePins(files) {
  for (const { name, source } of files) {
    const stages = new Set()
    for (const line of source.replace(/\\\r?\n/g, '').split(/\r?\n/)) {
      const trimmed = line.trim()
      if (!trimmed || trimmed.startsWith('#')) continue
      const from = trimmed.match(/^FROM\s+(?:--\S+\s+)*(\S+)(?:\s+AS\s+(\S+))?/i)
      if (from) {
        const image = from[1]
        const isStage = stages.has(image.toLowerCase())
        if (!isStage && image.toLowerCase() !== 'scratch' && !/@sha256:[0-9a-f]{64}$/i.test(image)) {
          throw new Error(`${name}: base image "${image}" must be pinned by sha256 digest`)
        }
        if (from[2]) stages.add(from[2].toLowerCase())
        continue
      }
      for (const copyFrom of trimmed.matchAll(/--from=([^\s]+)/gi)) {
        const ref = copyFrom[1]
        const isStage = stages.has(ref.toLowerCase()) || /^\d+$/.test(ref)
        if (!isStage && !/@sha256:[0-9a-f]{64}$/i.test(ref)) {
          throw new Error(`${name}: COPY --from image "${ref}" must be pinned by sha256 digest`)
        }
      }
      for (const segment of trimmed.split(/&&|\|\||;|\|/)) {
        const apt = segment.match(/\bapt(?:-get)?\b\s+(?:-\S+\s+)*install\b(.*)$/)
        if (!apt) continue
        if (segment.includes('--only-upgrade')) {
          throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
        }
        for (const pkg of aptPackages(apt[1])) {
          if (!/^[\w.+-]+(?::[\w-]+)?=[A-Za-z0-9][A-Za-z0-9.+:~_-]*$/.test(pkg)) {
            throw new Error(`${name}: apt package "${pkg}" must be pinned to an exact version`)
          }
        }
      }
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  verifyImagePins(loadDockerfiles(fileURLToPath(new URL('../', import.meta.url))))
  console.log('Runtime image pins: PASS')
}
