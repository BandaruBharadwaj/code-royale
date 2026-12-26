import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, beforeEach, vi } from 'vitest'

import { FakeSocket } from './fakeSocket.js'

// The real editor needs a real browser. It is tried out there by hand.
vi.mock('../components/monaco.js', () => import('./fakeEditor.js'))

beforeEach(() => {
  FakeSocket.all = []
  vi.stubGlobal('WebSocket', FakeSocket)
})

afterEach(() => {
  cleanup()
  localStorage.clear()
})
