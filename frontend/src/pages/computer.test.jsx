import { act, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import { ASHA, fakeServer, GUEST, problem, session } from '../test/fakeServer.js'
import { currentPath, open } from '../test/open.jsx'

const inSeconds = (seconds) => new Date(Date.now() + seconds * 1000).toISOString()

const YOU = { username: 'Asha', displayName: 'Asha R.', avatarKey: 'gem', rating: 1000, state: 'READY', attempts: [] }
const ROBOT = { username: 'Royale-Bot', displayName: 'Royale Bot', avatarKey: 'robot', rating: null, state: 'READY', attempts: [] }
const QUESTION = {
  slug: 'power-pair',
  title: 'Power pair',
  difficulty: 'HARD',
  topic: 'HASH_MAPS',
  statement: 'Add up.',
  starterCode: 'class Solution {\n}\n',
  timeLimitMs: 2000,
  examples: [{ arguments: [{ name: 'a', value: '1' }], expected: '1' }],
  hiddenTests: 3,
}
const battle = (changes) => ({
  id: 'b1',
  revision: 1,
  matchType: 'COMPUTER',
  status: 'COUNTDOWN',
  difficulty: 'HARD',
  inviteCode: null,
  startsAt: inSeconds(5),
  serverTime: inSeconds(0),
  question: null,
  you: YOU,
  opponent: ROBOT,
  work: null,
  result: null,
  rematchOffered: false,
  ...changes,
})
const points = { total: 0, correctness: 0, time: 0, efficiency: 0, ratingBefore: null, ratingAfter: null }
const won = (lines, changes) =>
  battle({
    status: 'COMPLETED',
    revision: 9,
    question: QUESTION,
    startsAt: inSeconds(-300),
    deadlineAt: inSeconds(300),
    endedAt: inSeconds(-1),
    result: {
      outcome: 'WIN',
      endReason: 'CLINCHED',
      you: { ...points, total: 950, correctness: 800, time: 90, efficiency: 60 },
      opponent: { ...points, total: 400, correctness: 400 },
      reward: {
        xp: lines.reduce((sum, [, , xp]) => sum + xp, 0),
        lines: lines.map(([source, name, xp]) => ({ source, name, xp })),
        newLevel: null,
        newRank: null,
      },
    },
    ...changes,
  })

const signedIn = (routes) =>
  fakeServer({ 'POST /auth/refresh': session(ASHA), 'GET /battles/current': [204, ''], ...routes })
const user = () => userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
const pass = (seconds) => act(() => vi.advanceTimersByTimeAsync(seconds * 1000))

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
})

afterEach(() => {
  vi.useRealTimers()
})

test('the arena starts a battle against the computer at once', async () => {
  const server = signedIn({
    'GET /players/Asha': [200, ASHA],
    'POST /battles/computer': () => [201, battle()],
    'GET /battles/b1': () => [200, battle()],
  })
  open('/arena')
  await user().click(await screen.findByRole('radio', { name: 'Hard' }))
  await user().dblClick(screen.getByRole('button', { name: 'Play the computer' }))

  expect(await screen.findByRole('heading', { name: 'Get ready' })).toBeInTheDocument()
  expect(currentPath()).toBe('/battle/b1')
  expect(server.to('POST /battles/computer').map(({ body }) => body)).toEqual([{ difficulty: 'HARD' }])
})

test('during the battle, the computer has a name but no rating', async () => {
  const running = () =>
    battle({
      status: 'IN_PROGRESS',
      question: QUESTION,
      startsAt: inSeconds(-10),
      deadlineAt: inSeconds(590),
      work: { submissionsLeft: 20, nextSubmissionAt: null, lastSubmission: null },
    })
  signedIn({ 'GET /battles/b1': () => [200, running()] })
  open('/battle/b1')

  await screen.findByRole('progressbar', { name: 'Tests passed by Royale Bot' })
  expect(document.querySelector('.progress--rival .progress__name').textContent.trim()).toBe('Royale Bot')
})

test('nobody has to wait long for an opponent', async () => {
  const waiting = () => [
    200,
    {
      state: 'WAITING',
      battleId: null,
      difficulty: 'HARD',
      since: inSeconds(-15),
      ratingFrom: 900,
      ratingTo: 1100,
      serverTime: inSeconds(0),
    },
  ]
  const since = inSeconds(-15)
  const server = signedIn({
    'GET /matchmaking/queue': () => [200, { ...waiting()[1], since }],
    'DELETE /matchmaking/queue': [204, ''],
    'POST /battles/computer': [problem(503, 'Please try again.'), [201, battle()]],
    'GET /battles/b1': () => [200, battle()],
  })
  open('/battle/find')
  await screen.findByRole('heading', { name: 'Looking for an opponent' })
  expect(screen.queryByRole('button', { name: 'Play the computer' })).not.toBeInTheDocument()

  await pass(6)
  await user().click(screen.getByRole('button', { name: 'Play the computer' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Please try again.')
  await user().click(screen.getByRole('button', { name: 'Play the computer' }))

  expect(await screen.findByRole('heading', { name: 'Get ready' })).toBeInTheDocument()
  expect(server.to('POST /battles/computer').at(-1).body).toEqual({ difficulty: 'HARD' })
})

test('the result says what a battle against the computer is worth', async () => {
  signedIn({ 'GET /battles/b1': () => [200, won([['PRACTICE', null, 160], ['DAILY', null, 10]])] })
  open('/battle/b1')

  expect(await screen.findByRole('heading', { name: 'Victory' })).toBeInTheDocument()
  expect(screen.getByText(/Battles against the computer are practice/)).toBeInTheDocument()
  expect(screen.queryByText(/three battles within 24 hours/)).not.toBeInTheDocument()
  expect(screen.getByText('First solution of this question').textContent).toBe('First solution of this question +160 XP')
  expect(screen.getByRole('link', { name: 'Watch the replay' })).toHaveAttribute('href', '/battle/b1/replay')
  expect(screen.queryByRole('link', { name: 'Keep your progress' })).not.toBeInTheDocument()
})

test('a rematch with the computer needs no lobby', async () => {
  signedIn({
    'GET /battles/b1': () => [200, won([])],
    'POST /battles/b1/rematch': () => [201, battle({ id: 'b2' })],
    'GET /battles/b2': () => [200, battle({ id: 'b2' })],
  })
  open('/battle/b1')
  await user().click(await screen.findByRole('button', { name: 'Rematch' }))

  expect(await screen.findByRole('heading', { name: 'Get ready' })).toBeInTheDocument()
  await waitFor(() => expect(currentPath()).toBe('/battle/b2'))
})

test('guests learn after the battle how to keep what they have won', async () => {
  signedIn({ 'POST /auth/refresh': session(GUEST), 'GET /battles/b1': () => [200, won([['PRACTICE', null, 160]])] })
  open('/battle/b1')
  await screen.findByRole('heading', { name: 'Victory' })

  const hint = within(screen.getByRole('complementary'))
  expect(hint.getByRole('link', { name: 'Keep your progress' })).toHaveAttribute('href', '/account')
})

test('without a result there is no replay', async () => {
  signedIn({ 'GET /battles/b1': () => [200, won([], { status: 'VOID', result: null })] })
  open('/battle/b1')

  await screen.findByRole('heading', { name: 'This battle does not count' })
  expect(screen.queryByRole('link', { name: 'Watch the replay' })).not.toBeInTheDocument()
})
