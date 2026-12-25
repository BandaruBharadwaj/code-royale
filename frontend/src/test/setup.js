import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

// The real editor needs a real browser. It is tried out there by hand.
vi.mock('../components/monaco.js', () => import('./fakeEditor.js'))

afterEach(() => {
  cleanup()
  localStorage.clear()
})
