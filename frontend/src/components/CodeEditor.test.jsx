import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'

import CodeEditor from './CodeEditor.jsx'

/** The file of the full editor. It arrives when the test says so. */
const download = vi.hoisted(() => {
  const createEditor = vi.fn(() => ({ dispose() {} }))
  const file = {}
  file.promise = new Promise((resolve) => (file.arrive = () => resolve({ createEditor })))
  return { ...file, createEditor }
})
vi.mock('./monaco.js', () => download.promise)

afterEach(() => vi.useRealTimers())

test('nobody waits longer than 10 seconds for the full editor, and it does not replace the simple one later', async () => {
  vi.useFakeTimers()
  const onChange = vi.fn()
  render(<CodeEditor label="Your solution" initialValue="class Solution {}" onChange={onChange} />)
  act(() => vi.advanceTimersByTime(9_900))
  expect(screen.getByRole('status')).toHaveTextContent('Loading the editor…')
  act(() => vi.advanceTimersByTime(200))
  expect(screen.getByRole('alert')).toHaveTextContent('could not be loaded')
  const field = screen.getByRole('textbox', { name: 'Your solution' })
  expect(field).toHaveValue('class Solution {}')
  vi.useRealTimers()

  await userEvent.type(field, ' // Mine')
  expect(onChange).toHaveBeenLastCalledWith('class Solution {} // Mine')
  await act(async () => {
    download.arrive()
    await import('./monaco.js')
  })
  expect(download.createEditor).not.toHaveBeenCalled()
  expect(field).toBeInTheDocument()
  expect(field).toHaveValue('class Solution {} // Mine')
})
