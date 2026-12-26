import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'

import { ASHA, fakeServer, NO_ANSWER, problem, session } from '../test/fakeServer.js'
import { currentSearch, open } from '../test/open.jsx'

const NUMBERS = { rating: 1016, wins: 3, losses: 2, draws: 1, xp: 1460, level: 5, rank: 'APPRENTICE', bestStreak: 4 }
const shopOf = (coins, ...owned) => ({
  coins,
  avatars: [
    { key: 'crown', price: 0, owned: true },
    { key: 'gem', price: 0, owned: true },
    { key: 'ghost', price: 25, owned: owned.includes('ghost') },
    { key: 'dragon', price: 250, owned: owned.includes('dragon') },
  ],
})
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
  expect(record()).toEqual(['Rating1016', 'Won3', 'Lost2', 'Drawn1'])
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
    'GET /users/me/avatars': [200, shopOf(0)],
    'PATCH /users/me': ({ body }) => [200, { ...ASHA, ...body }],
  })
  open('/players/asha')

  await userEvent.click(await screen.findByRole('button', { name: 'Edit profile' }))
  expect(await screen.findByRole('radio', { name: 'Gem' })).toBeChecked()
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
    'GET /users/me/avatars': [200, shopOf(0)],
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
  const server = fakeServer({ 'POST /auth/refresh': session(), 'GET /users/me/avatars': [200, shopOf(0)] })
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
  expect(record()).toEqual(['Rating1016', 'Won3', 'Lost2', 'Drawn0'])
  expect(screen.getByRole('heading', { name: 'Apprentice' })).toBeInTheDocument()
  expect(screen.getByText('Level 5, 1,460 XP, best streak 4 days')).toBeInTheDocument()
  expect(document.querySelector('img')).toBeNull()
  expect(screen.queryByRole('button', { name: 'Edit profile' })).not.toBeInTheDocument()
})

test('everybody sees what a player has unlocked', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /players/Ben': [200, { username: 'Ben', displayName: 'Ben', avatarKey: 'ghost', bio: null, memberSince: ASHA.memberSince, ...NUMBERS, bestStreak: 0 }],
    'GET /players/Ben/achievements': [
      200,
      [
        { code: 'FIRST_WIN', title: 'First victory', description: 'Win a battle' },
        { code: 'FIRST_SOLVE', title: 'First light', description: 'Solve your first question' },
      ],
    ],
  })
  open('/players/Ben')

  await screen.findByRole('heading', { name: 'Achievements' })
  expect(screen.getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'First victoryWin a battle',
    'First lightSolve your first question',
  ])
  expect(screen.getByText('Level 5, 1,460 XP')).toBeInTheDocument()
})

// ---- Avatars

test('an avatar can be bought and worn', async () => {
  const server = fakeServer({
    'POST /auth/refresh': session(),
    'GET /users/me/avatars': [200, shopOf(26)],
    'POST /users/me/avatars/ghost': [200, shopOf(1, 'ghost')],
    'PATCH /users/me': ({ body }) => [200, { ...ASHA, ...body }],
  })
  const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  // The arena links to this address
  open('/players/Asha?edit')

  const ghost = await screen.findByRole('button', { name: 'Buy Ghost for 25 coins' })
  expect(screen.getByText(/You have 26 coins/)).toBeInTheDocument()
  expect(screen.queryByRole('radio', { name: 'Ghost' })).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Buy Dragon for 250 coins' })).toBeDisabled()
  await userEvent.click(ghost)
  expect(confirm).toHaveBeenLastCalledWith('Buy Ghost for 25 coins? You will have 1 coin left.')
  expect(server.to('POST /users/me/avatars/ghost')).toHaveLength(0)
  const asked = server.to('GET /users/me/progress').length

  await userEvent.click(ghost)

  expect(await screen.findByRole('radio', { name: 'Ghost' })).toBeChecked()
  // The button is gone, so the keyboard continues at the new avatar
  expect(screen.getByRole('radio', { name: 'Ghost' })).toHaveFocus()
  expect(screen.getByText(/You have 1 coin,/)).toBeInTheDocument()
  expect(server.to('GET /users/me/progress')).toHaveLength(asked + 1)
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))
  expect(await screen.findByRole('button', { name: 'Edit profile' })).toHaveFocus()
  expect(server.to('PATCH /users/me')[0].body.avatarKey).toBe('ghost')
  // Otherwise the form would open again after a reload
  expect(currentSearch()).toBe('')
})

test('a refused purchase is explained', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /users/me/avatars': [200, shopOf(30)],
    'POST /users/me/avatars/ghost': problem(409, 'You need 5 more coins for this avatar.'),
  })
  vi.spyOn(window, 'confirm').mockReturnValue(true)
  open('/players/Asha?edit')

  await userEvent.click(await screen.findByRole('button', { name: 'Buy Ghost for 25 coins' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('You need 5 more coins for this avatar.')
  expect(screen.getByRole('radio', { name: 'Gem' })).toBeChecked()
})

test('without the avatars, the rest of the profile can still be changed', async () => {
  const server = fakeServer({
    'POST /auth/refresh': session(),
    'GET /users/me/avatars': NO_ANSWER,
    'PATCH /users/me': ({ body }) => [200, { ...ASHA, ...body }],
  })
  open('/players/Asha?edit')

  const form = within(await screen.findByRole('form', { name: 'Edit profile' }))
  expect(await form.findByText(/^The avatars could not be loaded/)).toBeInTheDocument()
  await userEvent.click(form.getByRole('button', { name: 'Save' }))
  await screen.findByRole('button', { name: 'Edit profile' })
  expect(server.to('PATCH /users/me')[0].body).toEqual({ displayName: 'Asha R.', bio: 'Hello\nthere' })
})

test('a missing player is explained', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /players/nobody': problem(404, 'There is no player with this name.'),
  })
  open('/players/nobody')

  expect(await screen.findByRole('alert')).toHaveTextContent('There is no player with this name.')
})
