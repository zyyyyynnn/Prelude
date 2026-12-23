import fs from 'node:fs'
import { pathToFileURL } from 'node:url'

function logicalLines(source) {
  return source
    .replace(/\\\r?\n/g, ' ')
    .split(/\r?\n/)
}

export function verifyImagePins(files) {
  for (const { name, source } of files) {
    for (const line of logicalLines(source)) {
      const trimmed = line.trim()
      const from = trimmed.match(/^FROM\s+(?:--\S+\s+)*(\S+)/i)
      if (from && from[1].toLowerCase() !== 'scratch') {
        if (!/@sha256:[0-9a-f]{64}$/i.test(from[1])) {
          throw new Error(`${name}: base image "${from[1]}" must be pinned by sha256 digest`)
        }
        continue
      }
      if (/--only-upgrade\b/.test(trimmed) && /apt-get\s+install/.test(trimmed)) {
        throw new Error(`${name}: apt-get install must not use --only-upgrade; pin exact versions`)
      }
      const apt = trimmed.match(/apt-get\s+install\s+(.*)$/)
      if (apt) {
        const segment = apt[1].split('&&')[0]
        const packages = segment.split(/\s+/).filter((token) => token && !token.startsWith('-'))
        for (const pkg of packages) {
          if (!/^[\w.+-]+(?::[\w-]+)?=[^\s]+$/.test(pkg)) {
            throw new Error(`${name}: apt package "${pkg}" must be pinned to an exact version`)
          }
        }
      }
    }
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const read = (relative) => fs.readFileSync(new URL(relative, import.meta.url), 'utf8')
  verifyImagePins([
    { name: 'backend/Dockerfile', source: read('../backend/Dockerfile') },
    { name: 'frontend/Dockerfile', source: read('../frontend/Dockerfile') },
  ])
  console.log('Runtime image pins: PASS')
}
