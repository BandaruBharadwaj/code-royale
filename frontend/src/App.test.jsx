import { screen } from '@testing-library/react'
import { expect, test } from 'vitest'

import { fakeServer, problem, session } from './test/fakeServer.js'
import { open } from './test/open.jsx'

const UP = [200, { status: 'UP' }]

test('the start page invites guests to sign up or log in', async () => {
  fakeServer({ 'GET /status': UP, 'POST /auth/refresh': problem(401, 'Please sign in.') })
  open('/')

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Same question')
  expect(await screen.findByText('Server online')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Create your account' })).toHaveAttribute('href', '/register')
  expect(screen.getByRole('link', { name: 'Log in' })).toHaveAttribute('href', '/login')
})

test('the start page leads members to the arena', async () => {
  fakeServer({ 'GET /status': UP, 'POST /auth/refresh': session() })
  open('/')

  expect(await screen.findByRole('link', { name: 'Go to the arena' })).toHaveAttribute('href', '/arena')
  expect(screen.queryByRole('link', { name: 'Log in' })).not.toBeInTheDocument()
})

test('an unknown address leads back to the start page', () => {
  fakeServer({ 'POST /auth/refresh': problem(401, 'Please sign in.') })
  open('/nothing-here')

  expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('There is no page here')
  expect(screen.getByRole('link', { name: 'Go to the start page' })).toHaveAttribute('href', '/')
})
