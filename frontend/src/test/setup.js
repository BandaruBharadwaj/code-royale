import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, beforeEach, vi } from 'vitest'

import { FakeSocket } from './fakeSocket.js'

// The real editor needs a real browser. It is tried out there by hand.
vi.mock('../components/monaco.js', () => import('./fakeEditor.js'))

// jsdom has the element, but it cannot open it
HTMLDialogElement.prototype.showModal ??= function showModal() {
  this.open = true
}
HTMLDialogElement.prototype.close ??= function close() {
  this.open = false
  this.dispatchEvent(new Event('close'))
}

beforeEach(() => {
  // jsdom has no place to scroll to
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {})
  FakeSocket.all = []
  vi.stubGlobal('WebSocket', FakeSocket)
})

afterEach(() => {
  cleanup()
  localStorage.clear()
})
