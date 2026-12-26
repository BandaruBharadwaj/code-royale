import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'

import { ASHA, fakeServer, problem, session } from '../test/fakeServer.js'
import { open } from '../test/open.jsx'

const NUMBERS = { rating: 1016, wins: 3, losses: 2, draws: 1, xp: 460 }
const record = () => [...document.querySelectorAll('.record div')].map((place) => place.textContent)

test.each(['/players/asha', '/arena'])('your own results are up to date on %s', async (path) => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /players/asha': [200, { ...ASHA, ...NUMBERS }],
    'GET /players/Asha': [200, { ...ASHA, ...NUMBERS }],
    'GET /battles/current': [204, ''],
  })
  open(path)

  expect(await screen.findByText('1016')).toBeInTheDocument()
  expect(record()).toEqual(['Rating1016', 'Won3', 'Lost2', 'Drawn1', 'XP460'])
})

test('without the results, the rest of your profile is still there', async () => {
  fakeServer({ 'POST /auth/refresh': session(), 'GET /players/Asha': problem(500, 'Something went wrong.') })
  open('/players/Asha')

  expect(await screen.findByText('The rating and results could not be loaded.')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Edit profile' })).toBeInTheDocument()
})

test('your own profile can be edited', async () => {
  const server = fakeServer({
    'POST /auth/refresh': session(),
    'PATCH /users/me': ({ body }) => [200, { ...ASHA, ...body }],
  })
  open('/players/asha')

  await userEvent.click(await screen.findByRole('button', { name: 'Edit profile' }))
  expect(screen.getByRole('radio', { name: 'Gem' })).toBeChecked()
  await userEvent.clear(screen.getByLabelText('Display name'))
  await userEvent.type(screen.getByLabelText('Display name'), 'Queen Asha')
  await userEvent.click(screen.getByRole('radio', { name: 'Crown' }))
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  expect(await screen.findByRole('heading', { name: 'Queen Asha' })).toBeInTheDocument()
  // The name at the top of the page follows at once
  expect(screen.getByRole('link', { name: 'Queen Asha' })).toBeInTheDocument()
  expect(server.to('PATCH /users/me')[0].body).toEqual({
    displayName: 'Queen Asha',
    bio: 'Hello\nthere',
    avatarKey: 'crown',
  })
})

test('a refused change stays in the form with its explanation', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'PATCH /users/me': problem(400, 'Please check the marked fields.', { bio: 'Use at most 300 characters' }),
  })
  open('/players/Asha')

  await userEvent.click(await screen.findByRole('button', { name: 'Edit profile' }))
  await userEvent.type(screen.getByLabelText('Bio'), '!')
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  await waitFor(() => expect(screen.getByLabelText('Bio')).toHaveAccessibleDescription(/at most 300/))
  expect(screen.getByLabelText('Bio')).toHaveValue('Hello\nthere!')
})

test('cancelling changes nothing', async () => {
  const server = fakeServer({ 'POST /auth/refresh': session() })
  open('/players/Asha')

  await userEvent.click(await screen.findByRole('button', { name: 'Edit profile' }))
  expect(screen.getByLabelText('Display name')).toHaveFocus()
  await userEvent.type(screen.getByLabelText('Display name'), ' the Great')
  await userEvent.click(screen.getByRole('button', { name: 'Cancel' }))

  expect(screen.getByRole('heading', { name: 'Asha R.' })).toBeInTheDocument()
  expect(server.to('PATCH /users/me')).toHaveLength(0)
  expect(screen.getByRole('button', { name: 'Edit profile' })).toHaveFocus()
})

test('other profiles can be read but not edited, and their text is never run as HTML', async () => {
  const bio = '<img src=x onerror="alert(1)">'
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /players/Ben': [
      200,
      { username: 'Ben', displayName: 'Ben', avatarKey: 'unknown', bio, memberSince: ASHA.memberSince, ...NUMBERS, draws: 0 },
    ],
  })
  open('/players/Ben')

  expect(await screen.findByText(bio)).toBeInTheDocument()
  expect(screen.getByText('@Ben, playing since December 2026')).toBeInTheDocument()
  expect(record()).toEqual(['Rating1016', 'Won3', 'Lost2', 'Drawn0', 'XP460'])
  expect(document.querySelector('img')).toBeNull()
  expect(screen.queryByRole('button', { name: 'Edit profile' })).not.toBeInTheDocument()
})

test('a missing player is explained', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /players/nobody': problem(404, 'There is no player with this name.'),
  })
  open('/players/nobody')

  expect(await screen.findByRole('alert')).toHaveTextContent('There is no player with this name.')
})
