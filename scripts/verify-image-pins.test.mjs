import test from 'node:test'
import assert from 'node:assert/strict'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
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

test('rejects apt-global options that take an argument', () => {
  for (const run of [
    'apt-get -o APT::Acquire::Retries=3 install -y curl',
    'apt-get -c /tmp/apt.conf install -y curl',
    'apt-get -a amd64 install -y curl',
    'apt -o APT::X=Y install -y curl',
    'apt-get --only-upgrade -c /tmp/apt.conf install bar=1.0',
  ]) {
    assert.throws(
      () => verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN ${run}\n` }]),
      /apt package "curl" must be pinned to an exact version|--only-upgrade/,
      run,
    )
  }
})

test('accepts documented apt option forms with pinned packages', () => {
  assert.doesNotThrow(() =>
    verifyImagePins([
      {
        name: 'Dockerfile',
        source: `${pinned}\nRUN apt-get install -y --target-release noble --only-upgrade=false foo=1.0 # pinned\nRUN apt-get install -yt noble bar=2.0 > /tmp/apt.log 2>&1\n`,
      },
    ]),
  )
})

test('does not let a comment continuation swallow the next instruction', () => {
  assert.throws(
    () => verifyImagePins([{ name: 'Dockerfile', source: '# note \\\nFROM alpine:3.19\n' }]),
    /base image "alpine:3.19" must be pinned by sha256 digest/,
  )
})

test('accepts a comment line inside a continued RUN', () => {
  assert.doesNotThrow(() =>
    verifyImagePins([
      {
        name: 'Dockerfile',
        source: `${pinned}\nRUN apt-get install -y \\\n# pinned\nfoo=1.0\n`,
      },
    ]),
  )
})

test('rejects uppercase digests and space-form COPY --from', () => {
  assert.throws(
    () => verifyImagePins([{ name: 'Dockerfile', source: `FROM example/image:1@sha256:${'A'.repeat(64)}\n` }]),
    /must be pinned by sha256 digest/,
  )
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `${pinned} AS build\nFROM scratch\nCOPY --from alpine:3.19 /src /src\n` },
      ]),
    /COPY --from image "alpine:3.19" must be pinned by sha256 digest/,
  )
})

test('enumeration covers nested and suffixed Dockerfiles and fails on empty trees', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'image-pins-'))
  try {
    assert.throws(() => loadDockerfiles(root), /no Dockerfiles found/)
    fs.mkdirSync(path.join(root, 'build'))
    fs.writeFileSync(path.join(root, 'build', 'Dockerfile'), 'FROM alpine:3.19\n')
    assert.throws(() => verifyImagePins(loadDockerfiles(root)), /build\/Dockerfile.*must be pinned/)
    fs.writeFileSync(path.join(root, 'build', 'Dockerfile'), pinned)
    fs.writeFileSync(path.join(root, 'service.dockerfile'), 'FROM alpine:3.19\n')
    assert.throws(() => verifyImagePins(loadDockerfiles(root)), /service\.dockerfile.*must be pinned/)
  } finally {
    fs.rmSync(root, { recursive: true, force: true })
  }
})

test('rejects documented argument-taking apt options in global position', () => {
  for (const run of [
    'apt-get --host-architecture amd64 install -y curl',
    'apt-get -P prof install -y curl',
    'apt-get --build-profiles prof install -y curl',
    'apt-get -S 20240101 install -y curl',
    'apt-get --snapshot 20240101 install -y curl',
    'apt-get -to install -y curl',
    'apt-get install -y -tnobleapt curl',
  ]) {
    assert.throws(
      () => verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN ${run}\n` }]),
      /apt package "curl" must be pinned to an exact version/,
      run,
    )
  }
})

test('rejects target-release package syntax and remote deb URLs', () => {
  for (const pkg of ['curl/noble', 'curl>/tmp/log', 'https://example.com/curl.deb']) {
    assert.throws(
      () => verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN apt-get install -y ${pkg}\n` }]),
      /must be pinned to an exact version/,
      pkg,
    )
  }
  assert.doesNotThrow(() =>
    verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN apt-get install -y ./local.deb foo=1.0\n` }]),
  )
})

test('catches JSON-form, quoted-subcommand, and subshell apt invocations', () => {
  for (const run of [
    'RUN ["apt-get", "install", "-y", "curl"]',
    'RUN apt-get "install" -y curl',
    'RUN (apt-get install -y curl)',
  ]) {
    assert.throws(
      () => verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\n${run}\n` }]),
      /apt package "curl" must be pinned to an exact version/,
      run,
    )
  }
})

test('catches multi-whitespace COPY --from and space-form RUN --mount', () => {
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `${pinned} AS build\nFROM scratch\nCOPY --from  alpine:3.19 /src /src\n` },
      ]),
    /COPY --from image "alpine:3.19" must be pinned/,
  )
  assert.throws(
    () =>
      verifyImagePins([
        { name: 'Dockerfile', source: `${pinned}\nRUN --mount type=bind,from=alpine:3.19 true\n` },
      ]),
    /RUN --mount from image "alpine:3.19" must be pinned/,
  )
})

test('only-upgrade before a non-install subcommand is not flagged', () => {
  assert.doesNotThrow(() =>
    verifyImagePins([{ name: 'Dockerfile', source: `${pinned}\nRUN apt-get --only-upgrade update\n` }]),
  )
  assert.doesNotThrow(() =>
    verifyImagePins([
      { name: 'Dockerfile', source: `${pinned}\nRUN apt-get install -y foo=1.0 < input\n` },
    ]),
  )
})

test('enumeration covers Containerfile and multi-segment names', () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'image-pins-'))
  try {
    fs.writeFileSync(path.join(root, 'Containerfile'), 'FROM alpine:3.19\n')
    assert.throws(() => verifyImagePins(loadDockerfiles(root)), /Containerfile.*must be pinned/)
    fs.writeFileSync(path.join(root, 'Containerfile'), pinned)
    fs.writeFileSync(path.join(root, 'Dockerfile-prod-v2'), 'FROM alpine:3.19\n')
    assert.throws(() => verifyImagePins(loadDockerfiles(root)), /Dockerfile-prod-v2.*must be pinned/)
  } finally {
    fs.rmSync(root, { recursive: true, force: true })
  }
})

test('repository Dockerfiles satisfy the pin policy', () => {
  assert.doesNotThrow(() =>
    verifyImagePins(loadDockerfiles(fileURLToPath(new URL('../', import.meta.url)))),
  )
})
