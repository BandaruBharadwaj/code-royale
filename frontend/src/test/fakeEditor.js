import { vi } from 'vitest'

/** Has the same function as monaco.js, but it is only a text field. */
export const createEditor = vi.fn((element, { label, value, readOnly, onChange }) => {
  const field = document.createElement('textarea')
  field.setAttribute('aria-label', label)
  field.value = value
  field.readOnly = readOnly
  field.addEventListener('input', () => onChange(field.value))
  element.append(field)
  return { dispose: () => field.remove() }
})
