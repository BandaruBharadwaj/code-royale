import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'

import { ASHA, fakeServer, NO_ANSWER, problem, progressOf, session } from '../test/fakeServer.js'
import { connectLive, FakeSocket, NOTIFICATIONS, openSockets } from '../test/fakeSocket.js'
import { currentPath, open } from '../test/open.jsx'

const NUMBERS = { rating: 1016, wins: 3, losses: 2, draws: 1, xp: 1240, level: 5, rank: 'APPRENTICE', bestStreak: 4 }
const HACKER_NEXT = { xp: 1240, level: 5, levelStartsAt: 1000, nextLevelAt: 1500, rank: 'APPRENTICE', nextRank: 'HACKER', nextRankAt: 5000 }
const ARENA = { 'GET /players/Asha': [200, { ...ASHA, ...NUMBERS }], 'GET /battles/current': [204, ''] }

let seconds = 0
/** Every list is newer than the one before. */
const newsOf = (...items) => ({
  unread: items.filter((item) => !item.read).length,
  items,
  serverTime: new Date(Date.parse('2026-12-26T10:00:00Z') + ++seconds * 1000).toISOString(),
})
const practice = (id, changes) => ({
  id,
  type: 'REWARD',
  payload: {
    battleId: null,
    reward: { xp: 50, lines: [{ source: 'PRACTICE', name: 'Echo', xp: 40 }, { source: 'DAILY', name: null, xp: 10 }], newLevel: null, newRank: null, ...changes },
  },
  createdAt: '2026-12-26T09:00:00Z',
  read: false,
})
const rematch = (id) => ({ id, type: 'REMATCH', payload: { battleId: 'b1', name: 'Ben' }, createdAt: '2026-12-26T09:00:00Z', read: false })
const read = (item) => ({ ...item, read: true })

const signedIn = (routes) => fakeServer({ 'POST /auth/refresh': session(ASHA), ...ARENA, ...routes })
const toasts = () => [...document.querySelectorAll('.toast')].map((toast) => within(toast))
const bell = (name) => screen.findByRole('button', { name })

afterEach(() => {
  vi.useRealTimers()
})

// ---- The player card

test('the arena shows rank, level, streak and coins', async () => {
  signedIn({
    'GET /users/me/progress': [200, progressOf({ ...HACKER_NEXT, coins: 124, streak: { days: 4, best: 4 } })],
  })
  open('/arena')

  const card = within(await screen.findByRole('region', { name: 'Your player card' }))
  expect(await card.findByText('Apprentice')).toBeInTheDocument()
  expect(card.getByText('Level 5, 1,240 XP')).toBeInTheDocument()
  expect(card.getByText('260 XP to level 6. The rank Hacker begins at 5,000 XP.')).toBeInTheDocument()
  const bar = card.getByRole('progressbar', { name: 'Level 6' })
  expect(bar).toHaveAttribute('aria-valuenow', '240')
  expect(bar).toHaveAttribute('aria-valuemax', '500')
  expect(card.getByText('4 days')).toBeInTheDocument()
  expect(card.getByText('124')).toBeInTheDocument()
  expect(card.getByRole('link', { name: 'avatars' })).toHaveAttribute('href', '/players/Asha?edit')
  expect(screen.getByRole('link', { name: /Level 5, 1,240 XP, achievements$/ })).toBeInTheDocument()
})

test.each([
  [{ days: 0 }, '0 days', /^Solve a question before .* to start one\.$/],
  [{ days: 1 }, '1 day', /^Solve a question before .* to keep it\.$/],
  [{ days: 2, countedToday: true }, '2 days', /^Today counts\. The next day begins at .*\.$/],
])('the streak %o is explained', async (streak, days, text) => {
  signedIn({ 'GET /users/me/progress': [200, progressOf({ streak })] })
  open('/arena')

  expect(await screen.findByText(days)).toBeInTheDocument()
  expect(screen.getByText(text)).toBeInTheDocument()
})

test('the day ends at a time on the clock of the player', async () => {
  const midnight = '2026-12-27T00:00:00Z'
  signedIn({ 'GET /users/me/progress': [200, progressOf({ streak: { dayEndsAt: midnight } })] })
  open('/arena')

  const local = new Date(midnight).toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })
  expect(await screen.findByText(`Solve a question before ${local} to start one.`)).toBeInTheDocument()
})

test('legends have no rank to reach any more', async () => {
  signedIn({
    'GET /users/me/progress': [200, progressOf({ xp: 40_100, level: 28, levelStartsAt: 37_800, nextLevelAt: 40_600, rank: 'LEGEND', nextRank: null, nextRankAt: null })],
  })
  open('/arena')

  expect(await screen.findByText('Legend')).toBeInTheDocument()
  expect(screen.getByText('500 XP to level 29')).toBeInTheDocument()
})

test('without the numbers, everything else still works', async () => {
  signedIn({ 'GET /users/me/progress': NO_ANSWER, 'GET /notifications': problem(500, 'Something went wrong.') })
  open('/arena')

  expect(await screen.findByText('1016')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Achievements' })).toBeInTheDocument()
  await userEvent.click(await bell('Notifications'))
  expect(screen.getByText('They could not be loaded.')).toBeInTheDocument()
})

// ---- Notifications

test('the bell counts and shows notifications, and marks them as read', async () => {
  const server = signedIn({
    'GET /notifications': [200, newsOf(rematch(9), practice(8, { newLevel: 2 }), read(practice(7)))],
    'POST /notifications/read': () => [200, newsOf(read(rematch(9)), read(practice(8)), read(practice(7)))],
  })
  open('/arena')

  await userEvent.click(await bell('Notifications, 2 new'))

  const list = within(screen.getByRole('region', { name: 'Notifications' }))
  expect(list.getByText('Ben wants a rematch')).toBeInTheDocument()
  expect(list.getByRole('link', { name: 'Answer' })).toHaveAttribute('href', '/battle/b1')
  expect(list.getAllByText('First solution of “Echo”')).toHaveLength(2)
  expect(await bell('Notifications')).toHaveAttribute('aria-expanded', 'true')
  expect(server.to('POST /notifications/read')[0].body).toEqual({ upTo: 9 })
  // They stay marked until the list is closed
  const marks = () => [...document.querySelectorAll('.bell__list > ul > li')].map((item) => item.dataset.new)
  expect(marks()).toEqual(['true', 'true', 'false'])
  expect(toasts()).toHaveLength(0)

  await userEvent.keyboard('{Escape}')
  expect(screen.queryByRole('region', { name: 'Notifications' })).not.toBeInTheDocument()
  expect(await bell('Notifications')).toHaveFocus()
  await userEvent.click(await bell('Notifications'))
  expect(marks()).toEqual(['false', 'false', 'false'])
  expect(server.to('POST /notifications/read')).toHaveLength(1)
  await userEvent.click(screen.getByRole('heading', { name: 'Ready, Asha R.?' }))
  expect(screen.queryByRole('region', { name: 'Notifications' })).not.toBeInTheDocument()
})

test('a list without notifications says how to get one', async () => {
  signedIn({})
  open('/arena')
  await screen.findByText('1016')

  await userEvent.click(await bell('Notifications'))

  expect(await screen.findByText(/^Nothing yet/)).toBeInTheDocument()
})

test('something new is shown at once and stays in the bell', async () => {
  let answer = newsOf(practice(1))
  let xp = 0
  signedIn({
    'GET /notifications': () => [200, answer],
    'GET /users/me/progress': () => [200, progressOf({ xp })],
  })
  open('/arena')
  await bell('Notifications, 1 new')
  const socket = await connectLive()
  // What was there before belongs to the bell only
  expect(toasts()).toHaveLength(0)

  xp = 50
  answer = newsOf(practice(2, { newLevel: 3 }), practice(1))
  await socket.push(answer, NOTIFICATIONS)

  expect(toasts()).toHaveLength(1)
  expect(toasts()[0].getByText('+50 XP')).toBeInTheDocument()
  expect(toasts()[0].getAllByRole('listitem').map((line) => line.textContent)).toEqual([
    'First solution of “Echo” +40 XP',
    'Daily bonus +10 XP',
    'You are now level 3',
  ])
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(await screen.findByRole('link', { name: /, 50 XP, achievements$/ })).toBeInTheDocument()
  await userEvent.click(toasts()[0].getByRole('button', { name: 'Close' }))
  expect(toasts()).toHaveLength(0)
  expect(await bell('Notifications, 2 new')).toBeInTheDocument()
})

test('a message disappears by itself, but not under the mouse', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  const pass = (time) => act(() => vi.advanceTimersByTimeAsync(time * 1000))
  let answer = newsOf()
  signedIn({ 'GET /notifications': () => [200, answer] })
  open('/arena')
  await screen.findByText('1016')
  const socket = await connectLive()
  await pass(0.1)
  answer = newsOf(practice(1))
  await socket.push(answer, NOTIFICATIONS)

  fireEvent.pointerEnter(document.querySelector('.toast'))
  await pass(30)
  expect(toasts()).toHaveLength(1)
  fireEvent.pointerLeave(document.querySelector('.toast'))
  await pass(8)
  expect(toasts()).toHaveLength(1)
  await pass(1.5)
  expect(toasts()).toHaveLength(0)
})

test('an offer that is withdrawn or read in another tab disappears', async () => {
  let answer = newsOf()
  signedIn({ 'GET /notifications': () => [200, answer] })
  open('/arena')
  await screen.findByText('1016')
  const socket = await connectLive()
  answer = newsOf(rematch(2), practice(1))
  await socket.push(answer, NOTIFICATIONS)
  expect(toasts()).toHaveLength(2)

  answer = newsOf(read(practice(1)))
  await socket.push(answer, NOTIFICATIONS)

  expect(toasts()).toHaveLength(0)
  expect(await bell('Notifications')).toBeInTheDocument()
})

test('a late answer does not bring old news back', async () => {
  const old = newsOf()
  let answer = old
  signedIn({ 'GET /notifications': () => [200, answer] })
  open('/arena')
  await screen.findByText('1016')
  const socket = await connectLive()

  await socket.push(newsOf(practice(1)), NOTIFICATIONS)
  await waitFor(() => expect(toasts()).toHaveLength(1))
  await socket.push(old, NOTIFICATIONS)

  expect(toasts()).toHaveLength(1)
})

test('after a lost connection the page catches up', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  let answer = newsOf()
  signedIn({ 'GET /notifications': () => [200, answer] })
  open('/arena')
  await screen.findByText('1016')
  const socket = await connectLive()
  await socket.drop()
  answer = newsOf(practice(1))

  await act(() => vi.advanceTimersByTimeAsync(1500))
  await connectLive()

  await waitFor(() => expect(toasts()).toHaveLength(1))
  expect(openSockets()).toHaveLength(1)
})

test('all pages share one connection', async () => {
  signedIn({ 'GET /questions': [200, []], 'GET /achievements': [200, []] })
  open('/arena')
  await screen.findByText('1016')
  const socket = await connectLive()

  await userEvent.click(screen.getByRole('link', { name: 'Practice' }))
  await userEvent.click(screen.getByRole('link', { name: /achievements$/ }))
  await userEvent.click(screen.getByRole('link', { name: 'Arena' }))

  expect(FakeSocket.all).toEqual([socket])
})

test('after logging out nobody listens any more, and the next player starts fresh', async () => {
  const BEN = { ...ASHA, username: 'Ben', displayName: 'Ben' }
  let answer = newsOf(practice(1))
  const server = signedIn({
    'GET /notifications': () => [200, answer],
    'GET /users/me/progress': ({ token }) => [200, progressOf({ xp: token === 'Bearer token-1' ? 77 : 5 })],
    'GET /players/Ben': [200, { ...BEN, ...NUMBERS }],
    'POST /auth/logout': [204, ''],
    'POST /auth/login': session(BEN, 'token-2'),
  })
  open('/arena')
  await bell('Notifications, 1 new')
  await connectLive()

  await userEvent.click(screen.getByRole('button', { name: 'Log out' }))
  await screen.findByLabelText('Email')
  expect(openSockets()).toHaveLength(0)
  answer = newsOf()
  await userEvent.type(screen.getByLabelText('Email'), 'ben@example.com')
  await userEvent.type(screen.getByLabelText('Password'), 'secret words')
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

  await screen.findByRole('heading', { name: 'Ready, Ben?' })
  expect(await bell('Notifications')).toBeInTheDocument()
  await waitFor(() => expect(screen.getByRole('link', { name: /, 5 XP, achievements$/ })).toBeInTheDocument())
  expect(server.to('POST /auth/login')).toHaveLength(1)
  expect((await connectLive()).token).toBe('Bearer token-2')
})

// ---- A new rank

test('a new rank fills the window until the player continues', async () => {
  let answer = newsOf()
  signedIn({ 'GET /notifications': () => [200, answer] })
  open('/arena')
  await screen.findByText('1016')
  const socket = await connectLive()

  answer = newsOf(practice(2, { newLevel: 5, newRank: 'APPRENTICE' }), practice(1))
  await socket.push(answer, NOTIFICATIONS)

  const dialog = screen.getByRole('dialog', { name: 'Apprentice' })
  expect(document.querySelectorAll('.new-rank .rank-badge__stripe')).toHaveLength(2)
  await userEvent.click(within(dialog).getByRole('button', { name: 'Continue' }))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('an old new rank is not celebrated again', async () => {
  signedIn({ 'GET /notifications': [200, newsOf(practice(2, { newLevel: 5, newRank: 'APPRENTICE' }))] })
  open('/arena')

  await bell('Notifications, 1 new')
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

// ---- Practice

test('solving a question in practice loads the new numbers, even without a live connection', async () => {
  let xp = 0
  let answer = newsOf()
  const question = {
    slug: 'echo',
    title: 'Echo',
    difficulty: 'EASY',
    topic: 'STRINGS',
    statement: 'Say it again.',
    starterCode: 'class Solution {}',
    timeLimitMs: 2000,
    examples: [{ arguments: [{ name: 'text', value: '"a"' }], expected: '"a"' }],
    hiddenTests: 1,
  }
  const result = (status) => ({ id: status, status, compilerMessage: null, testsPassed: 2, testsTotal: 2, runtimeMs: 100, memoryKb: 40_000, tests: [] })
  const server = signedIn({
    'GET /questions/echo': [200, question],
    'GET /users/me/progress': () => [200, progressOf({ xp })],
    'GET /notifications': () => [200, answer],
    'POST /questions/echo/submissions': [
      [202, result('WRONG_ANSWER')],
      () => {
        xp = 50
        answer = newsOf(practice(1))
        return [202, result('ACCEPTED')]
      },
    ],
  })
  open('/practice/echo')
  await waitFor(() => expect(screen.getByRole('link', { name: /, 0 XP, achievements$/ })).toBeInTheDocument())
  const asked = server.to('GET /users/me/progress').length

  await userEvent.click(await screen.findByRole('button', { name: 'Submit' }))
  await waitFor(() => expect(server.to('POST /questions/echo/submissions')).toHaveLength(1))
  await screen.findByRole('button', { name: 'Submit' })
  expect(server.to('GET /users/me/progress')).toHaveLength(asked)
  await userEvent.click(screen.getByRole('button', { name: 'Submit' }))

  await waitFor(() => expect(toasts()).toHaveLength(1))
  expect(screen.getByRole('link', { name: /, 50 XP, achievements$/ })).toBeInTheDocument()
})

// ---- Achievements

test('achievements show what is unlocked and how far the others are', async () => {
  const one = (code, title, goal, progress, unlockedAt = null) => ({ code, title, description: `About ${title}`, goal, progress, xp: 50, unlockedAt })
  signedIn({
    'GET /users/me/progress': [200, progressOf(HACKER_NEXT)],
    'GET /achievements': [
      200,
      [
        one('FIRST_SOLVE', 'First light', 1, 1, '2026-12-24T10:00:00Z'),
        one('SOLVED_5', 'Warmed up', 5, 3),
        one('CLEAN_WIN', 'Flawless', 1, 0),
        one('WINS_10', 'Contender', 10, 10),
      ],
    ],
  })
  open('/achievements')

  expect(await screen.findByText('1 of 4 unlocked. Each of them brings XP once.')).toBeInTheDocument()
  expect(await within(screen.getByRole('main')).findByText('Level 5, 1,240 XP')).toBeInTheDocument()
  expect(screen.getAllByRole('listitem').map((item) => [item.dataset.unlocked, item.textContent])).toEqual([
    ['true', 'First lightAbout First lightUnlocked on December 24, 2026+50 XP'],
    ['false', 'Warmed upAbout Warmed up3 of 5+50 XP'],
    ['false', 'FlawlessAbout Flawless+50 XP'],
    ['false', 'ContenderAbout ContenderYou have reached this. It unlocks with your next solved question or battle.+50 XP'],
  ])
  expect(screen.getByRole('progressbar', { name: 'Warmed up' })).toHaveAttribute('aria-valuenow', '3')
})

test('achievements that cannot be loaded are explained', async () => {
  signedIn({ 'GET /achievements': NO_ANSWER })
  open('/achievements')

  expect(await screen.findByRole('alert')).toHaveTextContent('The server cannot be reached')
})

// ---- Leaderboards

const line = (place, username, points) => ({ place, username, displayName: `${username}!`, avatarKey: 'bolt', level: 2, rank: 'ROOKIE_CODER', points })
const season = (changes) => ({ month: '2026-12', endsAt: '2027-01-01T00:00:00Z', isOver: false, previous: '2026-11', next: null, ...changes })
const lines = () => screen.getAllByRole('row').slice(1).map((row) => [...row.children].map((cell) => cell.textContent).join(' | '))

test('the ranking of the month shows everybody and marks your own line', async () => {
  const players = [line(1, 'Chen', 1200), line(2, 'Asha', 300), line(2, 'Ben', 300)]
  const server = signedIn({
    'GET /leaderboards': ({ params }) =>
      params.month
        ? [200, { board: 'MONTH', season: season({ month: '2026-11', isOver: true, previous: null, next: '2026-12' }), players: [players[0]], you: null }]
        : [200, { board: 'MONTH', season: season(), players, you: players[1] }],
  })
  open('/arena')
  await userEvent.click(await screen.findByRole('link', { name: 'Leaderboard' }))

  expect(await screen.findByRole('heading', { name: 'December 2026' })).toBeInTheDocument()
  expect(lines()).toEqual([
    '1 | Chen! | Rookie Coder, level 2 | 1,200',
    '2 | Asha! (you) | Rookie Coder, level 2 | 300',
    '2 | Ben! | Rookie Coder, level 2 | 300',
  ])
  expect(document.querySelectorAll('.ranking__you')).toHaveLength(1)
  expect(screen.getByRole('link', { name: 'Chen!' })).toHaveAttribute('href', '/players/Chen')
  expect(screen.getByRole('link', { name: 'This month' })).toHaveAttribute('aria-current', 'page')
  expect(server.to('GET /leaderboards')[0].params).toEqual({ board: 'MONTH', month: undefined })

  await userEvent.click(screen.getByRole('link', { name: 'November 2026' }))
  expect(await screen.findByText('This month is over.')).toBeInTheDocument()
  expect(server.to('GET /leaderboards')[1].params).toEqual({ board: 'MONTH', month: '2026-11' })
  expect(lines()).toHaveLength(1)
  expect(screen.getByText('You are not in this ranking.')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'December 2026' })).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'This month' })).not.toHaveAttribute('aria-current')
})

test('whoever is far down still sees their own place', async () => {
  signedIn({
    'GET /leaderboards': [200, { board: 'XP', season: null, players: [line(1, 'Chen', 9000)], you: line(53, 'Asha', 10) }],
  })
  open('/leaderboard?board=XP')

  await screen.findByRole('table')
  expect(lines()).toEqual(['1 | Chen! | Rookie Coder, level 2 | 9,000', '53 | Asha! (you) | Rookie Coder, level 2 | 10'])
  expect(screen.queryByText(/You are not in this ranking/)).not.toBeInTheDocument()
})

test('the ranking by rating needs no month', async () => {
  const server = signedIn({ 'GET /leaderboards': [200, { board: 'RATING', season: null, players: [], you: null }] })
  open('/leaderboard?board=RATING&month=2026-11')

  expect(await screen.findByText('Nobody has finished a battle yet. You could be the first.')).toBeInTheDocument()
  expect(server.to('GET /leaderboards')[0].params).toEqual({ board: 'RATING', month: undefined })
  expect(currentPath()).toBe('/leaderboard')
})

test('a month without a ranking is explained, and there is a way back', async () => {
  signedIn({
    'GET /leaderboards': ({ params }) =>
      params.month ? problem(404, 'There is no ranking for this month.') : [200, { board: 'MONTH', season: season(), players: [], you: null }],
  })
  open('/leaderboard?month=2020-01')

  expect(await screen.findByRole('alert')).toHaveTextContent('There is no ranking for this month.')
  await userEvent.click(screen.getByRole('link', { name: 'This month' }))
  expect(await screen.findByText(/^Nobody has earned XP in this month yet/)).toBeInTheDocument()
})
