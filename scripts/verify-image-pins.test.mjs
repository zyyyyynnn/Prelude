import test from 'node:test'
import assert from 'node:assert/strict'
import { fileURLToPath } from 'node:url'
import { loadDockerfiles, verifyImagePins } from './verify-image-pins.mjs'

const digest = `sha256:${'a'.repeat(64)}`
const pinned = `FROM example/image:1@${digest}`

test('accepts digest-pinned base images and exact apt versions', () => {
  assert.doesNotThrow(() =>
    verifyImagePins([
      {
        name: 'Dockerfile',
        source: `${pinned} AS build\nFROM scratch\nRUN apt-get install -y --no-install-recommends example=1.2.3 && apt-get clean\nCOPY --from=build /src /src\n`,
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

test('rejects an unpinned apt package in a later command segment', () => {
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `${pinned}\nRUN apt-get install -y foo=1.0 && apt-get install -y curl\n` },
      ]),
    /apt package "curl" must be pinned to an exact version/,
  )
})

test('rejects apt-global-option and apt variants', () => {
  for (const run of ['apt-get -y install curl', 'apt-get --only-upgrade install bar=1.0', 'apt install -y curl']) {
    assert.throws(
      () => verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN ${run}\n` }]),
      /apt package "curl" must be pinned to an exact version|--only-upgrade/,
      run,
    )
  }
})

test('rejects wildcard and variable apt versions', () => {
  for (const pkg of ['curl=*', 'curl=$CURL_VERSION']) {
    assert.throws(
      () => verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN apt-get install -y ${pkg}\n` }]),
      /must be pinned to an exact version/,
      pkg,
    )
  }
})

test('rejects apt-get install --only-upgrade', () => {
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `${pinned}\nRUN apt-get install -y --only-upgrade libc6=1.2.3\n` },
      ]),
    /must not use --only-upgrade/,
  )
})

test('rejects a floating COPY --from image', () => {
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `${pinned} AS build\nFROM scratch\nCOPY --from=alpine:3.19 /src /src\n` },
      ]),
    /COPY --from image "alpine:3.19" must be pinned by sha256 digest/,
  )
})

test('ignores comments and apt option arguments', () => {
  assert.doesNotThrow(() =>
    verifyImagePins([
      {
        name: 'Dockerfile',
        source: `${pinned}\n# apt-get install -y curl\nRUN apt-get install -y -t noble foo=1.0; apt-get clean\n`,
      },
    ]),
  )
})

test('repository Dockerfiles satisfy the pin policy', () => {
  assert.doesNotThrow(() =>
    verifyImagePins(loadDockerfiles(fileURLToPath(new URL('../', import.meta.url)))),
  )
})
