import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'

import { loadCode, saveCode } from '../components/savedCode.js'
import { ASHA, fakeServer, GUEST, NO_ANSWER, problem, session } from '../test/fakeServer.js'
import { currentPath, open } from '../test/open.jsx'

const SIGNED_OUT = problem(401, 'Please sign in.')
const NO_BATTLE = [204, '']
const UP = [200, { status: 'UP' }]
const inSeconds = (seconds) => new Date(Date.now() + seconds * 1000).toISOString()

const ROBOT = { username: 'Royale-Bot', displayName: 'Royale Bot', avatarKey: 'robot', rating: null, state: 'READY', attempts: [] }
const countdown = () => [
  200,
  {
    id: 'b1',
    revision: 1,
    matchType: 'COMPUTER',
    status: 'COUNTDOWN',
    difficulty: 'EASY',
    inviteCode: null,
    startsAt: inSeconds(5),
    serverTime: inSeconds(0),
    you: { ...GUEST, rating: 1000, state: 'READY', attempts: [] },
    opponent: ROBOT,
    result: null,
  },
]

const visitor = (routes) =>
  fakeServer({ 'GET /status': UP, 'POST /auth/refresh': SIGNED_OUT, 'POST /auth/guest': session(GUEST), ...routes })
const guest = (routes) => fakeServer({ 'POST /auth/refresh': session(GUEST), 'GET /battles/current': NO_BATTLE, ...routes })

/** The button waits until it is clear that nobody is signed in. */
async function playNow() {
  const button = await screen.findByRole('button', { name: 'Play now' })
  await waitFor(() => expect(button).toHaveAttribute('aria-disabled', 'false'))
  await userEvent.dblClick(button)
}

test('one click leads from the start page into a battle', async () => {
  const server = visitor({ 'POST /battles/computer': countdown, 'GET /battles/b1': countdown })
  open('/')
  await playNow()

  expect(await screen.findByRole('heading', { name: 'Get ready' })).toBeInTheDocument()
  expect(currentPath()).toBe('/battle/b1')
  const opponent = within(screen.getByRole('region', { name: 'Opponent' }))
  expect(opponent.getByText('Royale Bot')).toBeInTheDocument()
  expect(opponent.getByText('Computer')).toBeInTheDocument()
  expect(server.to('POST /auth/guest')).toHaveLength(1)
  expect(server.to('POST /battles/computer').map(({ body, token }) => [body, token])).toEqual([
    [{ difficulty: 'EASY' }, 'Bearer token-1'],
  ])
})

test('whoever has signed in in another tab keeps the account', async () => {
  const server = visitor({
    'POST /auth/refresh': [SIGNED_OUT, session(ASHA)],
    'POST /battles/computer': countdown,
    'GET /battles/b1': countdown,
  })
  open('/')
  await playNow()

  await screen.findByRole('heading', { name: 'Get ready' })
  expect(server.to('POST /auth/guest')).toHaveLength(0)
})

test('the start page explains why it did not work', async () => {
  visitor({ 'POST /auth/guest': problem(429, 'Too many new accounts. Please try again later.') })
  open('/')
  await playNow()

  expect(await screen.findByRole('alert')).toHaveTextContent('Too many new accounts.')
  await waitFor(() => expect(screen.getByRole('button', { name: 'Play now' })).toHaveAttribute('aria-disabled', 'false'))
  expect(currentPath()).toBe('/')
})

test('without a battle, the guest arrives in the arena', async () => {
  visitor({
    'POST /battles/computer': problem(409, 'You are already in a battle.'),
    'GET /battles/current': NO_BATTLE,
    'GET /players/Guest-k3v9qx': [200, GUEST],
  })
  open('/')
  await playNow()

  expect(await screen.findByRole('heading', { name: 'Ready, Guest k3v9qx?' })).toBeInTheDocument()
  expect(currentPath()).toBe('/arena')
})

test('a friend with an invite link can play without an account', async () => {
  visitor({
    'GET /battles/challenges/ABCDE23456': [
      200,
      { battleId: null, difficulty: 'EASY', challenger: { ...ASHA, rating: 1000 }, serverTime: inSeconds(0) },
    ],
  })
  open('/battle/lobby/ABCDE23456')
  await userEvent.click(await screen.findByRole('button', { name: 'Play as a guest' }))

  expect(await screen.findByRole('heading', { name: 'Asha R. challenges you' })).toBeInTheDocument()
  expect(currentPath()).toBe('/battle/lobby/ABCDE23456')
})

test('the way in for guests explains problems too', async () => {
  visitor({ 'POST /auth/guest': NO_ANSWER })
  open('/register')
  await userEvent.click(await screen.findByRole('button', { name: 'Play as a guest' }))

  expect(await screen.findByRole('alert')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Play as a guest' })).toHaveAttribute('aria-disabled', 'false')
})

test('a guest becomes a player and keeps the unfinished code', async () => {
  saveCode(GUEST.username, 'power-pair', 'class Solution { /* half */ }')
  const dana = { ...GUEST, username: 'Dana', displayName: 'Dana', email: 'dana@example.com', guest: false }
  const server = guest({
    'GET /players/Guest-k3v9qx': [200, GUEST],
    'GET /players/Dana': [200, dana],
    'POST /users/me/account': [problem(409, 'Taken', { username: 'This username is already taken' }), [200, dana]],
  })
  open('/arena')
  await userEvent.click(await screen.findByRole('link', { name: 'Keep your progress' }))
  await userEvent.type(await screen.findByLabelText('Email'), 'dana@example.com')
  await userEvent.type(screen.getByLabelText('Username'), 'Dana')
  await userEvent.type(screen.getByLabelText('Password'), 'correct horse battery')
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  await waitFor(() => expect(screen.getByLabelText('Username')).toHaveAccessibleDescription(/already taken/))
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))

  expect(await screen.findByRole('heading', { name: 'Ready, Dana?' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Keep your progress' })).not.toBeInTheDocument()
  expect(server.to('POST /users/me/account')[1]).toMatchObject({
    token: 'Bearer token-1',
    body: { email: 'dana@example.com', username: 'Dana', password: 'correct horse battery' },
  })
  await waitFor(() => expect(server.to('GET /players/Dana')[0]?.token).toBe('Bearer token-1'))
  expect(loadCode('Dana', 'power-pair')).toBe('class Solution { /* half */ }')
  expect(loadCode(GUEST.username, 'power-pair')).toBeNull()
})

test('only guests see the form for keeping their progress', async () => {
  fakeServer({ 'POST /auth/refresh': session(ASHA), 'GET /battles/current': NO_BATTLE, 'GET /players/Asha': [200, ASHA] })
  open('/account')

  expect(await screen.findByRole('heading', { name: 'Ready, Asha R.?' })).toBeInTheDocument()
  expect(currentPath()).toBe('/arena')
  expect(screen.queryByText(/You play as a guest/)).not.toBeInTheDocument()
})

test('a guest is warned before logging out for ever', async () => {
  const server = guest({ 'GET /players/Guest-k3v9qx': [200, GUEST], 'POST /auth/logout': [204, ''] })
  const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  open('/arena')

  await userEvent.click(await screen.findByRole('button', { name: 'Log out' }))
  expect(confirm).toHaveBeenCalledWith(expect.stringContaining('You cannot come back'))
  expect(server.to('POST /auth/logout')).toHaveLength(0)

  await userEvent.click(screen.getByRole('button', { name: 'Log out' }))
  expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
})
