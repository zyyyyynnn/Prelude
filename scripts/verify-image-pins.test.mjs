import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import { verifyImagePins } from './verify-image-pins.mjs'

const digest = `sha256:${'a'.repeat(64)}`

test('accepts digest-pinned base images and exact apt versions', () => {
  assert.doesNotThrow(() =>
    verifyImagePins([
      {
        name: 'Dockerfile',
        source: `FROM example/image:1@${digest} AS build\nFROM scratch\nRUN apt-get install -y --no-install-recommends example=1.2.3 && apt-get clean\n`,
      },
    ]),
  )
})

test('rejects a floating base image tag', () => {
  assert.throws(
    () => verifyImagePins([{ name: 'Dockerfile', source: 'FROM example/image:1\n' }]),
    /must be pinned by sha256 digest/,
  )
})

test('rejects an unpinned apt package', () => {
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `FROM example/image:1@${digest}\nRUN apt-get install -y curl\n` },
      ]),
    /apt package "curl" must be pinned to an exact version/,
  )
})

test('rejects apt-get install --only-upgrade', () => {
  assert.throws(
    () =>
      verifyImagePins([
        {
          name: 'Dockerfile',
          source: `FROM example/image:1@${digest}\nRUN apt-get install -y --only-upgrade libc6=1.2.3\n`,
        },
      ]),
    /must not use --only-upgrade/,
  )
})

test('repository Dockerfiles satisfy the pin policy', () => {
  const read = (relative) => fs.readFileSync(new URL(relative, import.meta.url), 'utf8')
  assert.doesNotThrow(() =>
    verifyImagePins([
      { name: 'backend/Dockerfile', source: read('../backend/Dockerfile') },
      { name: 'frontend/Dockerfile', source: read('../frontend/Dockerfile') },
    ]),
  )
})
