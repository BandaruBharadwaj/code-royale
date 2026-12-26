import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import App from '../App.jsx'
import { ASHA, fakeServer, NO_ANSWER, problem, session } from '../test/fakeServer.js'
import { currentPath, open } from '../test/open.jsx'

const QUEUE = '/matchmaking/queue'
const ID = 'b1'
const YOU = { username: 'Asha', displayName: 'Asha R.', avatarKey: 'gem', rating: 1000, state: 'JOINED' }
const BEN = { username: 'Ben', displayName: 'Ben', avatarKey: 'bolt', rating: 1040, state: 'JOINED' }

/** The server's clock is an hour ahead of the player's computer. */
const inSeconds = (seconds) => new Date(Date.now() + 3_600_000 + seconds * 1000).toISOString()

const battle = (changes) => ({
  id: ID,
  matchType: 'FRIEND',
  status: 'LOBBY',
  difficulty: 'MEDIUM',
  inviteCode: 'ABCDE23456',
  expiresAt: inSeconds(600),
  startsAt: null,
  serverTime: inSeconds(0),
  you: YOU,
  opponent: null,
  ...changes,
})
const readyCheck = (changes) => battle({ status: 'READY_CHECK', opponent: BEN, expiresAt: inSeconds(15), ...changes })
const random = (changes) => readyCheck({ matchType: 'RANDOM', inviteCode: null, ...changes })

const search = (state, changes) => ({ state, serverTime: inSeconds(0), battleId: null, ...changes })
const waiting = (seconds, changes) =>
  search('WAITING', { difficulty: 'HARD', since: inSeconds(-seconds), ratingFrom: 900, ratingTo: 1100, ...changes })

/** Answers with a fresh time, as a real server does. */
const always = (create) => () => [200, create()]

const signedIn = (routes) => fakeServer({ 'POST /auth/refresh': session(ASHA), ...routes })

/** Lets the time run, so that the page asks the server again. */
const pass = (seconds) => act(() => vi.advanceTimersByTimeAsync(seconds * 1000))

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
})

afterEach(() => {
  vi.useRealTimers()
})

const user = () => userEvent.setup({ advanceTimers: vi.advanceTimersByTime })

test('the arena starts a search with the chosen difficulty', async () => {
  const server = signedIn({
    'GET /battles/current': [204, ''],
    [`POST ${QUEUE}`]: always(() => waiting(0)),
    [`GET ${QUEUE}`]: always(() => waiting(0)),
    [`DELETE ${QUEUE}`]: [204, ''],
  })
  open('/arena')
  expect(await screen.findByRole('radio', { name: 'Medium' })).toBeChecked()

  await user().click(screen.getByRole('radio', { name: 'Hard' }))
  await user().dblClick(screen.getByRole('button', { name: 'Find a match' }))

  expect(await screen.findByRole('heading', { name: 'Looking for an opponent' })).toBeInTheDocument()
  expect(currentPath()).toBe('/battle/find')
  expect(server.to(`POST ${QUEUE}`).map((request) => request.body)).toEqual([{ difficulty: 'HARD' }])
})

test('the arena opens a lobby for a friend', async () => {
  const server = signedIn({
    'GET /battles/current': [204, ''],
    'POST /battles/challenges': [201, battle()],
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: always(battle),
  })
  open('/arena')

  await user().click(await screen.findByRole('button', { name: 'Challenge a friend' }))

  expect(await screen.findByRole('heading', { name: 'Invite your friend' })).toBeInTheDocument()
  expect(currentPath()).toBe('/battle/lobby/ABCDE23456')
  expect(screen.getByLabelText('Send this link to your friend')).toHaveValue(
    'http://localhost:3000/battle/lobby/ABCDE23456',
  )
  expect(screen.getByRole('timer')).toHaveTextContent('10:00')
  expect(screen.queryByRole('button', { name: 'I am ready' })).not.toBeInTheDocument()
  expect(server.to('POST /battles/challenges')[0].body).toEqual({ difficulty: 'MEDIUM' })
})

test('the arena leads back to an open lobby', async () => {
  signedIn({ 'GET /battles/current': [200, battle()] })
  open('/arena')

  expect(await screen.findByText('Your lobby is open.')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Back to the lobby' })).toHaveAttribute('href', '/battle/lobby/ABCDE23456')
})

test('the arena leads back to a random match', async () => {
  signedIn({ 'GET /battles/current': [200, random()] })
  open('/arena')

  expect(await screen.findByText('Ben is waiting for you.')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Go there' })).toHaveAttribute('href', '/battle/find')
})

test('a refusal shows the reason and the way to the open lobby', async () => {
  signedIn({
    'GET /battles/current': [[204, ''], [200, battle()]],
    'POST /battles/challenges': problem(409, 'You are already in a lobby.'),
  })
  open('/arena')
  await user().click(await screen.findByRole('button', { name: 'Challenge a friend' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('You are already in a lobby.')
  expect(await screen.findByRole('link', { name: 'Back to the lobby' })).toBeInTheDocument()
  expect(currentPath()).toBe('/arena')
  await user().click(screen.getByRole('button', { name: 'Challenge a friend' }))
  expect(await screen.findAllByRole('link', { name: 'Back to the lobby' })).toHaveLength(1)
  expect(screen.getByRole('button', { name: 'Challenge a friend' })).toHaveAttribute('aria-disabled', 'false')
})

test('copies the invite link', async () => {
  signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: always(battle),
  })
  open('/battle/lobby/ABCDE23456')
  const player = user()
  await player.click(await screen.findByRole('button', { name: 'Copy link' }))

  expect(await screen.findByRole('button', { name: 'Copied' })).toBeInTheDocument()
  expect(await navigator.clipboard.readText()).toBe('http://localhost:3000/battle/lobby/ABCDE23456')
})

test('selects the link if the browser does not allow copying', async () => {
  signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: always(battle),
  })
  open('/battle/lobby/ABCDE23456')
  const player = user()
  const button = await screen.findByRole('button', { name: 'Copy link' })
  vi.spyOn(navigator.clipboard, 'writeText').mockRejectedValue(new Error('not allowed'))
  await player.click(button)

  const field = screen.getByLabelText('Send this link to your friend')
  await waitFor(() => expect(field.selectionEnd - field.selectionStart).toBe(field.value.length))
  expect(screen.queryByRole('button', { name: 'Copied' })).not.toBeInTheDocument()
})

test('from the friend who joins to the page of the battle', async () => {
  let now = () => battle()
  const server = signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: always(() => now()),
    [`POST /battles/${ID}/ready`]: always(() => {
      now = () => readyCheck({ you: { ...YOU, state: 'READY' } })
      return now()
    }),
  })
  open('/battle/lobby/ABCDE23456')
  await screen.findByRole('heading', { name: 'Invite your friend' })
  expect(document.title).toBe('Code Royale')

  now = () => readyCheck()
  await pass(1)
  expect(screen.getByRole('heading', { name: 'Ben is here' })).toBeInTheDocument()
  expect(document.title).toBe('Ben is here! | Code Royale')
  expect(screen.queryByLabelText('Send this link to your friend')).not.toBeInTheDocument()
  expect(within(screen.getByRole('region', { name: 'Opponent' })).getByText('Rating 1040')).toBeInTheDocument()
  // Players with a keyboard only need to press Enter
  expect(screen.getByRole('button', { name: 'I am ready' })).toHaveFocus()

  await user().dblClick(screen.getByRole('button', { name: 'I am ready' }))
  expect(await screen.findByText('Waiting for Ben…')).toBeInTheDocument()
  expect(within(screen.getByRole('region', { name: 'You' })).getByText('Ready')).toBeInTheDocument()
  expect(within(screen.getByRole('region', { name: 'Opponent' })).getByText('Not ready yet')).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'I am ready' })).not.toBeInTheDocument()
  await waitFor(() => expect(document.title).toBe('Code Royale'))
  expect(server.to(`POST /battles/${ID}/ready`)).toHaveLength(1)

  const startsAt = inSeconds(5)
  const both = { you: { ...YOU, state: 'READY' }, opponent: { ...BEN, state: 'READY' } }
  now = () => readyCheck({ ...both, status: 'COUNTDOWN', expiresAt: null, startsAt })
  await pass(1)
  expect(screen.getByRole('heading', { name: 'Get ready' })).toBeInTheDocument()
  expect(screen.getByRole('timer')).toHaveTextContent(/^4$/)
  expect(currentPath()).toBe(`/battle/${ID}`)
  expect(document.title).toBe('Get ready! | Code Royale')
  expect(screen.queryByRole('button', { name: 'Leave' })).not.toBeInTheDocument()
  await pass(3)
  expect(screen.getByRole('timer')).toHaveTextContent(/^1$/)

  // It cannot take place, because the server was off
  now = () => readyCheck({ ...both, status: 'CANCELLED', expiresAt: null, startsAt })
  await pass(2)
  expect(screen.getByRole('heading', { name: 'No battle this time' })).toBeInTheDocument()
  expect(screen.getByText(/^Our server was not available/)).toBeInTheDocument()

  // The battle is over, so there is nothing to ask any more
  const asked = server.to(`GET /battles/${ID}`).length
  await pass(5)
  expect(server.to(`GET /battles/${ID}`)).toHaveLength(asked)
})

test('an invited player sees who it is and accepts', async () => {
  const server = signedIn({
    'GET /battles/challenges/ABCDE23456': [
      200,
      { battleId: null, difficulty: 'HARD', expiresAt: inSeconds(500), serverTime: inSeconds(0), challenger: BEN },
    ],
    'POST /battles/challenges/ABCDE23456/join': always(readyCheck),
    [`GET /battles/${ID}`]: always(readyCheck),
  })
  open('/battle/lobby/ABCDE23456')
  expect(await screen.findByRole('heading', { name: 'Ben challenges you' })).toBeInTheDocument()
  expect(screen.getByText('Hard')).toBeInTheDocument()
  // Opening a link alone must not bind anybody
  expect(server.to('POST /battles/challenges/ABCDE23456/join')).toHaveLength(0)

  await user().dblClick(screen.getByRole('button', { name: 'Accept the challenge' }))

  expect(await screen.findByRole('button', { name: 'I am ready' })).toBeInTheDocument()
  expect(server.to('POST /battles/challenges/ABCDE23456/join')).toHaveLength(1)
})

test('somebody else was faster', async () => {
  signedIn({
    'GET /battles/challenges/ABCDE23456': [
      200,
      { battleId: null, difficulty: 'HARD', expiresAt: inSeconds(500), serverTime: inSeconds(0), challenger: BEN },
    ],
    'POST /battles/challenges/ABCDE23456/join': problem(409, 'Somebody else has already joined this challenge.'),
    'GET /battles/current': [204, ''],
  })
  open('/battle/lobby/ABCDE23456')
  await user().click(await screen.findByRole('button', { name: 'Accept the challenge' }))

  expect(await screen.findByRole('alert')).toHaveTextContent('Somebody else has already joined this challenge.')
  expect(screen.getByRole('button', { name: 'Accept the challenge' })).toHaveAttribute('aria-disabled', 'false')
})

test('a closed challenge says so', async () => {
  signedIn({ 'GET /battles/challenges/OLD': problem(404, 'This challenge is not open.') })
  open('/battle/lobby/OLD')

  expect(await screen.findByRole('alert')).toHaveTextContent('This challenge is not open.')
})

test('guests sign in first and then see the challenge', async () => {
  fakeServer({
    'POST /auth/refresh': problem(401, 'Please sign in.'),
    'POST /auth/login': session(ASHA),
    'GET /battles/challenges/ABCDE23456': [
      200,
      { battleId: null, difficulty: 'HARD', expiresAt: inSeconds(500), serverTime: inSeconds(0), challenger: BEN },
    ],
  })
  open('/battle/lobby/ABCDE23456')
  const player = user()
  await player.type(await screen.findByLabelText('Email'), 'asha@example.com')
  await player.type(screen.getByLabelText('Password'), 'not a real one')
  await player.click(screen.getByRole('button', { name: 'Log in' }))

  expect(await screen.findByRole('heading', { name: 'Ben challenges you' })).toBeInTheDocument()
})

test('leaving a ready check goes back to the arena', async () => {
  const server = signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: always(readyCheck),
    [`POST /battles/${ID}/leave`]: always(() => readyCheck({ status: 'CANCELLED', you: { ...YOU, state: 'LEFT' } })),
    'GET /battles/current': [204, ''],
  })
  open('/battle/lobby/ABCDE23456')
  await user().click(await screen.findByRole('button', { name: 'Leave' }))

  await waitFor(() => expect(currentPath()).toBe('/arena'))
  expect(server.to(`POST /battles/${ID}/leave`)).toHaveLength(1)
})

test.each([
  ['Nobody joined within 10 minutes.', { opponent: null }],
  ['Ben left.', { opponent: { ...BEN, state: 'LEFT' } }],
  ['Ben did not press Ready in time.', { you: { ...YOU, state: 'READY' } }],
  ['You did not press Ready in time.', { opponent: { ...BEN, state: 'READY' } }],
])('a lobby that ended explains why: %s', async (reason, changes) => {
  signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: [200, readyCheck({ status: 'CANCELLED', expiresAt: null, ...changes })],
  })
  open('/battle/lobby/ABCDE23456')

  expect(await screen.findByRole('alert')).toHaveTextContent(reason)
  expect(screen.getByRole('link', { name: 'Back to the arena' })).toBeInTheDocument()
})

test('a short loss of the connection does not end the lobby', async () => {
  let answer = always(battle)
  signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: () => answer(),
  })
  open('/battle/lobby/ABCDE23456')
  await screen.findByRole('heading', { name: 'Invite your friend' })

  answer = () => NO_ANSWER
  await pass(1)
  expect(screen.getByRole('alert')).toHaveTextContent('The server cannot be reached.')
  expect(screen.getByRole('heading', { name: 'Invite your friend' })).toBeInTheDocument()

  answer = always(battle)
  await pass(1)
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

test('an old answer does not undo a click', async () => {
  let release
  let isSlow = false
  const old = readyCheck()
  signedIn({
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: async () => {
      if (isSlow) await new Promise((resolve) => (release = resolve))
      return [200, old]
    },
    [`POST /battles/${ID}/ready`]: always(() =>
      readyCheck({ you: { ...YOU, state: 'READY' }, serverTime: inSeconds(2) }),
    ),
  })
  open('/battle/lobby/ABCDE23456')
  const button = await screen.findByRole('button', { name: 'I am ready' })
  isSlow = true
  await pass(1)
  fireEvent.click(button)
  await screen.findByText('Waiting for Ben…')

  await act(async () => release())
  expect(screen.getByText('Waiting for Ben…')).toBeInTheDocument()
})

test('a reload continues the search and shows how it is going', async () => {
  let now = () => waiting(65)
  const server = signedIn({ [`GET ${QUEUE}`]: always(() => now()), [`DELETE ${QUEUE}`]: [204, ''] })
  open('/battle/find')

  expect(await screen.findByRole('heading', { name: 'Looking for an opponent' })).toBeInTheDocument()
  expect(screen.getByRole('timer')).toHaveTextContent('01:05')
  expect(screen.getByText(/Rating 900 to 1100/)).toBeInTheDocument()
  expect(screen.getByText('Hard')).toBeInTheDocument()

  now = () => search('WAITING')
  await pass(1)
  expect(screen.getByText('Almost there…')).toBeInTheDocument()
  expect(server.to(`POST ${QUEUE}`)).toHaveLength(0)
})

test('after a minute the page suggests a friend', async () => {
  const since = inSeconds(-57)
  signedIn({
    [`GET ${QUEUE}`]: always(() => waiting(0, { since })),
    [`DELETE ${QUEUE}`]: [204, ''],
    'POST /battles/challenges': [201, battle({ difficulty: 'HARD' })],
    'GET /battles/challenges/ABCDE23456': [200, { battleId: ID, serverTime: inSeconds(0) }],
    [`GET /battles/${ID}`]: always(battle),
  })
  open('/battle/find')
  await screen.findByRole('heading', { name: 'Looking for an opponent' })
  expect(screen.queryByRole('button', { name: 'Challenge a friend' })).not.toBeInTheDocument()

  await pass(4)
  await user().click(screen.getByRole('button', { name: 'Challenge a friend' }))
  expect(await screen.findByRole('heading', { name: 'Invite your friend' })).toBeInTheDocument()
})

test('stops searching on request', async () => {
  let now = () => waiting(3)
  const server = signedIn({
    [`GET ${QUEUE}`]: always(() => now()),
    [`DELETE ${QUEUE}`]: () => {
      now = () => search('NOT_WAITING')
      return [204, '']
    },
  })
  open('/battle/find')
  await user().click(await screen.findByRole('button', { name: 'Stop searching' }))

  expect(await screen.findByRole('heading', { name: 'Find a match' })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Find a match' })).toBeInTheDocument()
  expect(server.to(`DELETE ${QUEUE}`)).toHaveLength(1)
})

test('starts a search on the page itself', async () => {
  let now = () => search('NOT_WAITING')
  signedIn({
    [`GET ${QUEUE}`]: always(() => now()),
    [`DELETE ${QUEUE}`]: [204, ''],
    [`POST ${QUEUE}`]: always(() => {
      now = () => waiting(0)
      return now()
    }),
  })
  open('/battle/find')
  await user().click(await screen.findByRole('button', { name: 'Find a match' }))

  expect(await screen.findByRole('heading', { name: 'Looking for an opponent' })).toBeInTheDocument()
})

test('finding somebody does not end the search a second time', async () => {
  let now = () => waiting(3)
  const server = signedIn({
    [`GET ${QUEUE}`]: always(() => now()),
    [`DELETE ${QUEUE}`]: [204, ''],
    [`GET /battles/${ID}`]: always(random),
    'GET /battles/current': [204, ''],
  })
  open('/battle/find')
  await screen.findByRole('heading', { name: 'Looking for an opponent' })

  now = () => search('IN_BATTLE', { battleId: ID })
  await pass(1)
  expect(await screen.findByRole('heading', { name: 'Ben is here' })).toBeInTheDocument()
  expect(server.to(`DELETE ${QUEUE}`)).toHaveLength(0)

  await user().click(screen.getByRole('link', { name: 'Arena' }))
  expect(currentPath()).toBe('/arena')
  expect(server.to(`DELETE ${QUEUE}`)).toHaveLength(0)
})

test('leaving the page while waiting gives up the place', async () => {
  const server = signedIn({
    [`GET ${QUEUE}`]: always(() => waiting(3)),
    [`DELETE ${QUEUE}`]: [204, ''],
    'GET /battles/current': [204, ''],
  })
  open('/battle/find')
  await screen.findByRole('heading', { name: 'Looking for an opponent' })
  await user().click(screen.getByRole('link', { name: 'Arena' }))

  await waitFor(() => expect(server.to(`DELETE ${QUEUE}`)).toHaveLength(1))
  const asked = server.to(`GET ${QUEUE}`).length
  await pass(3)
  expect(server.to(`GET ${QUEUE}`)).toHaveLength(asked)
})

test('the double start of React in development does not end the search', async () => {
  const server = signedIn({ [`GET ${QUEUE}`]: always(() => waiting(3)), [`DELETE ${QUEUE}`]: [204, ''] })
  render(
    <StrictMode>
      <MemoryRouter initialEntries={['/battle/find']}>
        <App />
      </MemoryRouter>
    </StrictMode>,
  )

  await screen.findByRole('heading', { name: 'Looking for an opponent' })
  await pass(2)
  expect(server.to(`DELETE ${QUEUE}`)).toHaveLength(0)
})

test('if the opponent does not answer, the search goes on until the next match', async () => {
  let queue = () => search('IN_BATTLE', { battleId: ID })
  let first = () => random({ you: { ...YOU, state: 'READY' } })
  signedIn({
    [`GET ${QUEUE}`]: always(() => queue()),
    [`DELETE ${QUEUE}`]: [204, ''],
    [`GET /battles/${ID}`]: always(() => first()),
    'GET /battles/b2': always(() => random({ id: 'b2', opponent: { ...BEN, username: 'Chen', displayName: 'Chen' } })),
  })
  open('/battle/find')
  await screen.findByText('Waiting for Ben…')

  queue = () => waiting(12)
  first = () => random({ status: 'CANCELLED', you: { ...YOU, state: 'READY' } })
  await pass(1)
  expect(await screen.findByRole('heading', { name: 'Looking for an opponent' })).toBeInTheDocument()
  expect(screen.getByText('Ben did not press Ready in time. You keep your place in the line.')).toBeInTheDocument()

  queue = () => search('IN_BATTLE', { battleId: 'b2' })
  await pass(1)
  expect(await screen.findByRole('heading', { name: 'Chen is here' })).toBeInTheDocument()
})

test('whoever missed the ready check is not in the line any more', async () => {
  signedIn({
    [`GET ${QUEUE}`]: always(() => search('IN_BATTLE', { battleId: ID })),
    [`GET /battles/${ID}`]: [200, random({ status: 'CANCELLED', opponent: { ...BEN, state: 'READY' } })],
  })
  open('/battle/find')

  expect(await screen.findByText('You did not press Ready in time.')).toBeInTheDocument()
})

test('without random matches a friend can still be challenged', async () => {
  signedIn({ [`GET ${QUEUE}`]: problem(503, 'Random matches are not available at the moment.') })
  open('/battle/find')

  expect(await screen.findByRole('alert')).toHaveTextContent('Random matches are not available at the moment.')
  expect(screen.getByRole('button', { name: 'Challenge a friend' })).toBeInTheDocument()
})
