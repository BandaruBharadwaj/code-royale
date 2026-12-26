import { act, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'

import { getPlayer } from '../api/players.js'
import { ASHA, fakeServer, NO_ANSWER, problem, session } from '../test/fakeServer.js'
import { currentPath, currentSearch, open } from '../test/open.jsx'

const SIGNED_OUT = problem(401, 'Please sign in.')
const BEN = { username: 'Ben', displayName: 'Ben', avatarKey: 'star', bio: null, memberSince: ASHA.memberSince }

async function fill(fields) {
  for (const [label, value] of Object.entries(fields)) await userEvent.type(await screen.findByLabelText(label), value)
}

test('a returning player is signed in by the cookie', async () => {
  fakeServer({ 'POST /auth/refresh': session() })
  open('/arena')

  expect(screen.getByRole('status')).toHaveTextContent('Loading your profile')
  expect(await screen.findByRole('heading', { name: 'Ready, Asha R.?' })).toBeInTheDocument()
})

test('a guest signs in and arrives at the page they wanted', async () => {
  const server = fakeServer({
    'POST /auth/refresh': SIGNED_OUT,
    'POST /auth/login': session(),
    'GET /players/Ben': [200, BEN],
  })
  open('/players/Ben?from=ranking')

  await fill({ Email: 'asha@example.com', Password: ' secret words ' })
  expect(currentPath()).toBe('/login')
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

  expect(await screen.findByRole('heading', { name: 'Ben' })).toBeInTheDocument()
  expect(currentPath()).toBe('/players/Ben')
  expect(currentSearch()).toBe('?from=ranking')
  expect(server.to('POST /auth/login')[0].body).toEqual({ email: 'asha@example.com', password: ' secret words ' })
  expect(server.to('GET /players/Ben')[0].token).toBe('Bearer token-1')
})

test('a wrong password is explained and the form can be sent again', async () => {
  fakeServer({
    'POST /auth/refresh': SIGNED_OUT,
    'POST /auth/login': [problem(401, 'Email or password is wrong.'), session()],
  })
  open('/login')

  await fill({ Email: 'asha@example.com', Password: 'wrong' })
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Email or password is wrong.')

  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
  await screen.findByRole('heading', { name: 'Ready, Asha R.?' })
  expect(currentPath()).toBe('/arena')
})

test('signing up shows errors at their fields and moves the focus there', async () => {
  const server = fakeServer({
    'POST /auth/refresh': SIGNED_OUT,
    'POST /auth/register': [problem(409, 'Taken', { username: 'This username is already taken' }), session()],
  })
  open('/register')

  await fill({ Email: 'asha@example.com', Username: 'Asha', Password: 'correct horse battery' })
  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))

  const username = screen.getByLabelText('Username')
  await waitFor(() => expect(username).toHaveAccessibleDescription(/already taken/))
  expect(username).toBeInvalid()
  expect(username).toHaveFocus()
  expect(screen.getByLabelText('Email')).toBeValid()

  await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  await screen.findByRole('heading', { name: 'Ready, Asha R.?' })
  expect(server.to('POST /auth/register')[1].body).toEqual({
    email: 'asha@example.com',
    username: 'Asha',
    password: 'correct horse battery',
  })
})

test('an impatient double click sends the form once', async () => {
  let answer
  const server = fakeServer({
    'POST /auth/refresh': SIGNED_OUT,
    'POST /auth/login': () => new Promise((resolve) => (answer = resolve)),
  })
  open('/login')

  await fill({ Email: 'asha@example.com', Password: 'secret' })
  await userEvent.dblClick(screen.getByRole('button', { name: 'Log in' }))
  await userEvent.type(screen.getByLabelText('Password'), '{Enter}')
  answer(session())

  await screen.findByRole('heading', { name: 'Ready, Asha R.?' })
  expect(server.to('POST /auth/login')).toHaveLength(1)
})

test('an expired access token is renewed without the player noticing', async () => {
  const server = fakeServer({
    'POST /auth/refresh': [session(ASHA, 'old'), session(ASHA, 'new')],
    'GET /players/Ben': ({ token }) => (token === 'Bearer new' ? [200, BEN] : SIGNED_OUT),
  })
  open('/players/Ben')

  expect(await screen.findByRole('heading', { name: 'Ben' })).toBeInTheDocument()
  expect(server.to('POST /auth/refresh')).toHaveLength(2)
  expect(server.to('GET /players/Ben').map((request) => request.token)).toEqual(['Bearer old', 'Bearer new'])
})

test('requests that expire together share one renewal', async () => {
  const answer = ({ token }) => (token === 'Bearer new' ? [200, BEN] : SIGNED_OUT)
  const server = fakeServer({
    'POST /auth/refresh': [session(ASHA, 'old'), session(ASHA, 'new')],
    'GET /players/Ben': answer,
    'GET /players/Chen': answer,
  })
  open('/arena')
  await screen.findByRole('heading', { name: 'Ready, Asha R.?' })

  await act(() => Promise.all([getPlayer('Ben'), getPlayer('Chen')]))

  expect(server.to('POST /auth/refresh')).toHaveLength(2)
})

test('a renewal that arrives after logging out does not sign in again', async () => {
  let renewal
  const server = fakeServer({
    'POST /auth/refresh': [session(ASHA, 'old'), () => new Promise((resolve) => (renewal = resolve))],
    'POST /auth/logout': [204],
    'GET /players/Ben': SIGNED_OUT,
  })
  open('/players/Ben')
  await waitFor(() => expect(renewal).toBeDefined())

  await userEvent.click(screen.getByRole('button', { name: 'Log out' }))
  await screen.findByRole('heading', { name: 'Log in' })
  await act(async () => renewal(session(ASHA, 'late')))

  expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument()
  expect(server.to('GET /players/Ben')).toHaveLength(1)
})

test('when the sign-in has ended, the player signs in again and continues', async () => {
  const server = fakeServer({
    'POST /auth/refresh': [session(ASHA, 'old'), SIGNED_OUT],
    'POST /auth/login': session(ASHA, 'new'),
    'GET /players/Ben': ({ token }) => (token === 'Bearer new' ? [200, BEN] : SIGNED_OUT),
  })
  open('/players/Ben')

  await fill({ Email: 'asha@example.com', Password: 'secret' })
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

  expect(await screen.findByRole('heading', { name: 'Ben' })).toBeInTheDocument()
  expect(server.to('GET /players/Ben')).toHaveLength(2)
})

test('a request that stays forbidden is not repeated forever', async () => {
  const server = fakeServer({ 'POST /auth/refresh': session(), 'GET /players/Ben': SIGNED_OUT })
  open('/players/Ben')

  expect(await screen.findByRole('alert')).toHaveTextContent('Please sign in.')
  expect(server.to('GET /players/Ben')).toHaveLength(2)
})

test('logging out ends the session, and the next player starts fresh', async () => {
  const server = fakeServer({
    'POST /auth/refresh': session(),
    'POST /auth/logout': [204],
    'POST /auth/login': session({ ...BEN, email: 'ben@example.com', roles: ['PLAYER'] }),
  })
  open('/players/Asha')

  await userEvent.click(await screen.findByRole('button', { name: 'Log out' }))
  await fill({ Email: 'ben@example.com', Password: 'secret' })
  expect(currentPath()).toBe('/login')
  expect(screen.queryByText('Asha R.')).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

  await screen.findByRole('heading', { name: 'Ready, Ben?' })
  expect(currentPath()).toBe('/arena')
  expect(server.to('POST /auth/logout')).toHaveLength(1)
})

test('a failed logout is not presented as a logout', async () => {
  fakeServer({ 'POST /auth/refresh': session(), 'POST /auth/logout': NO_ANSWER })
  open('/arena')

  await userEvent.click(await screen.findByRole('button', { name: 'Log out' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('You are still signed in.')
  expect(currentPath()).toBe('/arena')
})

test('without an answer from the server the player can try again', async () => {
  fakeServer({ 'POST /auth/refresh': [NO_ANSWER, session()] })
  open('/arena')

  expect(await screen.findByRole('alert')).toHaveTextContent('The server does not answer')
  await userEvent.click(screen.getByRole('button', { name: 'Try again' }))

  expect(await screen.findByRole('heading', { name: 'Ready, Asha R.?' })).toBeInTheDocument()
})

test('a change is never repeated in the name of another player', async () => {
  // Meanwhile Ben has signed in in another tab, so the shared cookie is his
  const ben = { ...BEN, email: 'ben@example.com', roles: ['PLAYER'] }
  const server = fakeServer({
    'POST /auth/refresh': [session(ASHA, 'asha'), session(ben, 'ben')],
    'PATCH /users/me': ({ token }) => (token === 'Bearer ben' ? [200, ben] : SIGNED_OUT),
    'GET /players/Asha': [200, ASHA],
  })
  open('/players/Asha')

  await userEvent.click(await screen.findByRole('button', { name: 'Edit profile' }))
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  expect(await screen.findByRole('link', { name: 'Ben' })).toBeInTheDocument()
  await waitFor(() => expect(screen.queryByRole('form')).not.toBeInTheDocument())
  expect(server.to('PATCH /users/me').map((request) => request.token)).toEqual(['Bearer asha'])
})

test('the access token is never stored in the browser', async () => {
  fakeServer({ 'POST /auth/refresh': session() })
  open('/arena')

  await screen.findByRole('heading', { name: 'Ready, Asha R.?' })
  expect(localStorage).toHaveLength(0)
  expect(sessionStorage).toHaveLength(0)
  expect(document.cookie).toBe('')
})
