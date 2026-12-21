// The engine stores certificate aliases in lowercase, so alias fields show and send them that way.
export function toStoredAlias(alias) {
  return (alias ?? '').toLowerCase()
}

// Lowercases an alias text field as it is typed in, keeping the caret where it was, and returns the new value.
// While an input method is composing, the field is left alone; call this again when the composition ends.
export function lowercaseAliasInput(input, isComposing = false) {
  const { value, selectionStart, selectionEnd } = input
  const lower = toStoredAlias(value)
  if (isComposing || lower === value) {
    return value
  }

  input.value = lower
  if (selectionStart !== null) {
    // Lowercasing can lengthen text (U+0130 becomes i plus a combining dot), so measure what precedes each end.
    input.setSelectionRange(toStoredAlias(value.slice(0, selectionStart)).length, toStoredAlias(value.slice(0, selectionEnd)).length)
  }
  return lower
}
