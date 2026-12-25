import { act, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'

import { publicApi } from '../api/client.js'
import ServerStatus from './ServerStatus.jsx'

afterEach(() => vi.useRealTimers())

test('says it is checking until the server answers', () => {
  vi.spyOn(publicApi, 'get').mockReturnValue(new Promise(() => {}))
  render(<ServerStatus />)

  expect(screen.getByRole('status')).toHaveTextContent('Checking server')
})

test.each([
  ['the request fails', () => Promise.reject(new Error('refused'))],
  ['the answer is not from our server', () => Promise.resolve({ data: '<html></html>' })],
])('shows offline when %s', async (_reason, answer) => {
  vi.spyOn(publicApi, 'get').mockImplementation(answer)
  render(<ServerStatus />)

  expect(await screen.findByText('Server offline')).toBeInTheDocument()
})

test('notices when the server comes back', async () => {
  vi.useFakeTimers()
  vi.spyOn(publicApi, 'get')
    .mockRejectedValueOnce(new Error('refused'))
    .mockResolvedValue({ data: { status: 'UP' } })
  render(<ServerStatus />)

  await act(() => vi.advanceTimersByTimeAsync(0))
  expect(screen.getByRole('status')).toHaveTextContent('Server offline')

  await act(() => vi.advanceTimersByTimeAsync(30_000))
  expect(screen.getByRole('status')).toHaveTextContent('Server online')
})
