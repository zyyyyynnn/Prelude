import assert from 'node:assert/strict'
import { createHash } from 'node:crypto'
import test from 'node:test'
import { auditComments } from './verify-comments.mjs'

const hash = (text) => createHash('sha256').update(text).digest('hex')

test('accepts only explicitly allowed comments', () => {
  const observed = new Set()
  const allowed = new Map([
    [`sample.ts\tdoc\t${hash('allowed contract')}`, { exception: 2, proof: 'test fixture' }],
  ])

  assert.deepEqual(
    auditComments([{ kind: 'doc', text: 'allowed contract' }], 'sample.ts', allowed, observed),
    [],
  )
  assert.equal(observed.size, 1)
  assert.match(
    auditComments([{ kind: 'line', text: 'unregistered' }], 'sample.ts', allowed, new Set())[0],
    /no policy exception/,
  )
})

test('rejects forbidden comment markers before policy lookup', () => {
  const violations = auditComments(
    [{ kind: 'line', text: 'TODO remove this' }],
    'sample.ts',
    new Map(),
    new Set(),
  )

  assert.match(violations[0], /forbidden comment marker/)
})
