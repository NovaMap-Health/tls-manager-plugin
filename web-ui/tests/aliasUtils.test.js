import assert from 'node:assert/strict'
import test from 'node:test'
import { lowercaseAliasInput, toStoredAlias } from '../src/utils/aliasUtils.js'

// Just enough of an <input> for lowercaseAliasInput: its value, its selection, and setSelectionRange.
function field(value, selectionStart = value.length, selectionEnd = selectionStart) {
  return {
    value,
    selectionStart,
    selectionEnd,
    selections: [],
    setSelectionRange(start, end) {
      this.selections.push([start, end])
      this.selectionStart = start
      this.selectionEnd = end
    }
  }
}

test('toStoredAlias lowercases, and treats a missing alias as empty', () => {
  assert.equal(toStoredAlias('Server2'), 'server2')
  assert.equal(toStoredAlias('already-lower'), 'already-lower')
  assert.equal(toStoredAlias(null), '')
  assert.equal(toStoredAlias(undefined), '')
})

test('lowercaseAliasInput lowercases the field and keeps the caret where it was', () => {
  const input = field('abXc', 3)

  assert.equal(lowercaseAliasInput(input), 'abxc')
  assert.equal(input.value, 'abxc')
  assert.deepEqual(input.selections, [[3, 3]])
})

test('lowercaseAliasInput keeps a selected range selected', () => {
  const input = field('ABCD', 1, 3)

  lowercaseAliasInput(input)

  assert.equal(input.value, 'abcd')
  assert.deepEqual(input.selections, [[1, 3]])
})

test('lowercaseAliasInput keeps the caret after text that lowercasing lengthens', () => {
  // U+0130 (capital I with a dot) lowercases to two characters, i and a combining dot.
  const input = field('A\u0130b', 2)

  assert.equal(lowercaseAliasInput(input), 'ai\u0307b')
  assert.deepEqual(input.selections, [[3, 3]])
})

test('lowercaseAliasInput lowercases a field that reports no selection', () => {
  const input = field('ABC', null)

  assert.equal(lowercaseAliasInput(input), 'abc')
  assert.deepEqual(input.selections, [])
})

test('lowercaseAliasInput leaves an already lowercase field untouched', () => {
  const input = field('server2')

  assert.equal(lowercaseAliasInput(input), 'server2')
  assert.deepEqual(input.selections, [])
})

test('lowercaseAliasInput leaves text an input method is composing alone', () => {
  const input = field('Server2')

  assert.equal(lowercaseAliasInput(input, true), 'Server2')
  assert.equal(input.value, 'Server2')
  assert.deepEqual(input.selections, [])
})
