import { render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'

import { api } from './api/client.js'
import App from './App.jsx'

const open = (path) =>
  render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  )

beforeEach(() => {
  vi.spyOn(api, 'get').mockResolvedValue({ data: { status: 'UP' } })
})

test('the start page shows the headline and the server status', async () => {
  open('/')

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Same question')
  expect(await screen.findByText('Server online')).toBeInTheDocument()
})

test('an unknown address leads back to the start page', () => {
  open('/nothing-here')

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('There is no page here')
  expect(screen.getByRole('link', { name: 'Go to the start page' })).toHaveAttribute('href', '/')
})
