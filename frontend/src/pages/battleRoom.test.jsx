import { act, cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import { ASHA, fakeServer, NO_ANSWER, problem, progressOf, session } from '../test/fakeServer.js'
import { connectLive, FakeSocket, listensToBattles, NOTIFICATIONS, openSockets } from '../test/fakeSocket.js'
import { currentPath, open } from '../test/open.jsx'

const ID = 'b1'
const GET = `GET /battles/${ID}`
const RUN = `POST /battles/${ID}/run`
const SUBMIT = `POST /battles/${ID}/submissions`
const START = 'class Solution {\n}\n'

const QUESTION = {
  slug: 'power-pair',
  title: 'Power pair',
  difficulty: 'EASY',
  topic: 'HASH_MAPS',
  statement: 'Add up to the target.',
  starterCode: START,
  timeLimitMs: 2000,
  examples: [
    { arguments: [{ name: 'target', value: '9' }], expected: '[0,1]' },
    { arguments: [{ name: 'target', value: '8' }], expected: '[1,0]' },
  ],
  hiddenTests: 2,
}
const YOU = { username: 'Asha', displayName: 'Asha R.', avatarKey: 'gem', rating: 1000, state: 'READY', attempts: [] }
const CHEN = { username: 'Chen', displayName: 'Chen', avatarKey: 'bolt', rating: 1040, state: 'READY', attempts: [] }

/** The server's clock is an hour ahead of the player's computer. */
const inSeconds = (seconds) => new Date(Date.now() + 3_600_000 + seconds * 1000).toISOString()

let startsAt
let deadlineAt

const battle = (changes) => ({
  id: ID,
  revision: 5,
  matchType: 'RANDOM',
  status: 'IN_PROGRESS',
  difficulty: 'EASY',
  inviteCode: null,
  expiresAt: null,
  startsAt,
  deadlineAt,
  clinchedAt: null,
  endedAt: null,
  serverTime: inSeconds(0),
  question: QUESTION,
  you: YOU,
  opponent: CHEN,
  work: { submissionsLeft: 20, nextSubmissionAt: null, lastSubmission: null },
  result: null,
  rematchOffered: false,
  ...changes,
})
const score = (correctness, time, efficiency, ratingBefore = null, ratingAfter = null) => ({
  total: correctness + time + efficiency,
  correctness,
  time,
  efficiency,
  ratingBefore,
  ratingAfter,
})
const ended = (result, changes) =>
  battle({
    status: 'COMPLETED',
    revision: 7,
    endedAt: inSeconds(-1),
    result: { outcome: 'WIN', endReason: 'CLINCHED', you: score(800, 72, 80), opponent: score(400, 0, 0), reward: reward(), ...result },
    ...changes,
  })
/** For example reward([['BATTLE', null, 100]], { newLevel: 2 }). */
const reward = (lines = [], changes) => ({
  xp: lines.reduce((sum, line) => sum + line[2], 0),
  lines: lines.map(([source, name, xp]) => ({ source, name, xp })),
  newLevel: null,
  newRank: null,
  ...changes,
})
const attempt = (secondsAfterStart, testsPassed) => ({
  receivedAt: new Date(Date.parse(startsAt) + secondsAfterStart * 1000).toISOString(),
  checked: testsPassed !== undefined,
  testsPassed: testsPassed ?? null,
})
const submission = (status, passed = []) => ({
  id: 's1',
  status,
  compilerMessage: null,
  testsPassed: passed.filter(Boolean).length,
  testsTotal: 4,
  runtimeMs: 100,
  memoryKb: 40_000,
  tests: passed.map((isPassed, index) => ({ hidden: index > 1, passed: isPassed })),
})
const work = (lastSubmission, secondsToWait = 10) => ({
  submissionsLeft: 19,
  nextSubmissionAt: inSeconds(secondsToWait),
  lastSubmission,
})

const always = (create) => () => [200, create()]
const signedIn = (routes) => fakeServer({ 'POST /auth/refresh': session(ASHA), ...routes })
const pass = (seconds) => act(() => vi.advanceTimersByTimeAsync(seconds * 1000))
const user = () => userEvent.setup({ advanceTimers: vi.advanceTimersByTime })

const editor = () => screen.findByRole('textbox', { name: 'Your solution' })
const button = (name) => screen.getByRole('button', { name })
const tests = () => within(screen.getByRole('region', { name: 'Tests' }))
const feed = () =>
  within(screen.getByRole('log'))
    .queryAllByRole('listitem')
    .map((event) => event.textContent)
const progress = (name) => screen.getByRole('progressbar', { name: `Tests passed by ${name}` })

/** Opens the battle and types `code`. */
async function openBattle(code) {
  open(`/battle/${ID}`)
  const field = await editor()
  if (code) fireEvent.input(field, { target: { value: code } })
}

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  startsAt = inSeconds(-100)
  deadlineAt = inSeconds(500)
})

afterEach(() => {
  vi.useRealTimers()
})

// ---- The start

test('the question appears at the start, even without a message', async () => {
  startsAt = inSeconds(3)
  const countdown = () => battle({ status: 'COUNTDOWN', revision: 4, question: null, deadlineAt: null, work: null })
  const isEarly = () => Date.parse(inSeconds(0)) < Date.parse(startsAt)
  const server = signedIn({ [GET]: always(() => (isEarly() ? countdown() : battle())) })
  open(`/battle/${ID}`)
  expect(await screen.findByRole('heading', { name: 'Get ready' })).toBeInTheDocument()
  await connectLive()
  await pass(0.5)
  const asked = server.to(GET).length
  await pass(1.5)
  expect(server.to(GET)).toHaveLength(asked)
  expect(screen.queryByText('Power pair')).not.toBeInTheDocument()

  await pass(1.2)
  expect(screen.getByRole('heading', { name: 'Power pair' })).toBeInTheDocument()
  expect(await editor()).toHaveValue(START)
  expect(server.to(GET)).toHaveLength(asked + 1)
})

test('a battle that has not begun leads to its lobby', async () => {
  signedIn({
    [GET]: always(() => battle({ status: 'READY_CHECK', question: null, work: null, expiresAt: inSeconds(100) })),
    'GET /matchmaking/queue': [200, { state: 'IN_BATTLE', battleId: ID, serverTime: inSeconds(0) }],
  })
  open(`/battle/${ID}`)

  expect(await screen.findByRole('heading', { name: 'Chen is here' })).toBeInTheDocument()
  expect(currentPath()).toBe('/battle/find')
})

test('a wrong address says so', async () => {
  signedIn({ [GET]: problem(404, 'There is no battle at this address.') })
  open(`/battle/${ID}`)

  expect(await screen.findByRole('alert')).toHaveTextContent('There is no battle at this address.')
  await connectLive()
  expect(listensToBattles()).toBe(false)
})

// ---- Live

test('shows what the opponent does as soon as the server says so', async () => {
  const server = signedIn({ [GET]: always(battle) })
  await openBattle()
  const socket = await connectLive()
  expect(socket.url).toBe('ws://localhost:3000/ws')
  expect(socket.token).toBe('Bearer token-1')
  expect(listensToBattles()).toBe(true)
  expect(screen.getByText('Nobody has submitted code yet.')).toBeInTheDocument()
  await waitFor(() => expect(server.to(GET).length).toBeGreaterThan(1))
  const asked = server.to(GET).length

  await socket.push(battle({ revision: 6, opponent: { ...CHEN, attempts: [attempt(72)] } }))
  expect(feed()).toEqual(['01:12Chen submitted code…'])
  await socket.push(battle({ revision: 7, opponent: { ...CHEN, attempts: [attempt(72, 3)] } }))
  expect(feed()).toEqual(['01:12Chen passed 3 of 4 tests'])
  expect(progress('Chen')).toHaveAttribute('aria-valuenow', '3')
  expect(progress('Asha R.')).toHaveAttribute('aria-valuenow', '0')

  // The best code counts, and the newest event comes first
  const you = { ...YOU, attempts: [attempt(80, 2)] }
  await socket.push(battle({ revision: 8, you, opponent: { ...CHEN, attempts: [attempt(72, 3), attempt(90, 1)] } }))
  expect(feed()).toEqual([
    '01:30Chen passed 1 of 4 tests',
    '01:20You passed 2 of 4 tests',
    '01:12Chen passed 3 of 4 tests',
  ])
  expect(progress('Chen')).toHaveAttribute('aria-valuenow', '3')
  expect(server.to(GET)).toHaveLength(asked)
})

test('old news and other battles change nothing', async () => {
  signedIn({ [GET]: always(() => battle({ revision: 6, opponent: { ...CHEN, attempts: [attempt(72, 3)] } })) })
  await openBattle()
  const socket = await connectLive()

  await socket.push(battle({ revision: 5, serverTime: inSeconds(9) }))
  await socket.push(battle({ id: 'other', revision: 99 }))

  expect(feed()).toEqual(['01:12Chen passed 3 of 4 tests'])
})

test('news never take the keyboard away from the editor', async () => {
  signedIn({ [GET]: always(battle) })
  await openBattle()
  const socket = await connectLive()
  const field = await editor()
  field.focus()
  await user().type(field, '// mine')

  await socket.push(battle({ revision: 6, opponent: { ...CHEN, attempts: [attempt(72, 4)] } }))

  expect(field).toHaveFocus()
  expect(field).toHaveValue(`${START}// mine`)
})

test('without a live connection the page asks every second', async () => {
  let passed = 1
  const opponent = () => ({ ...CHEN, attempts: [attempt(72, passed)] })
  signedIn({ [GET]: always(() => battle({ revision: 5 + passed, opponent: opponent() })) })
  await openBattle()
  expect(feed()).toEqual(['01:12Chen passed 1 of 4 tests'])

  passed = 2
  await pass(1.1)
  expect(feed()).toEqual(['01:12Chen passed 2 of 4 tests'])
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

test('a lost connection is announced, and everything continues when it is back', async () => {
  let answer = always(battle)
  const server = signedIn({ [GET]: () => answer() })
  await openBattle('mine')
  const socket = await connectLive()

  answer = () => NO_ANSWER
  await socket.drop()
  expect(await screen.findByRole('alert')).toHaveTextContent('The connection is lost. We keep trying.')
  expect(await editor()).toHaveValue('mine')

  answer = always(() => battle({ revision: 9, opponent: { ...CHEN, attempts: [attempt(72, 2)] } }))
  await pass(1.5)
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(feed()).toEqual(['01:12Chen passed 2 of 4 tests'])
  expect(await editor()).toHaveValue('mine')

  // The new connection asks at once, because it does not know what it has missed
  const asked = server.to(GET).length
  const next = await connectLive()
  await waitFor(() => expect(server.to(GET)).toHaveLength(asked + 1))
  await next.push(battle({ revision: 10, opponent: { ...CHEN, attempts: [attempt(72, 4)] } }))
  expect(feed()).toEqual(['01:12Chen passed 4 of 4 tests'])
})

test('when the sign-in of the connection is over, it gets a new one', async () => {
  const server = fakeServer({
    'POST /auth/refresh': [session(ASHA), session(ASHA, 'token-2')],
    [GET]: always(battle),
  })
  await openBattle()
  const first = await connectLive()
  expect(first.token).toBe('Bearer token-1')

  await first.drop(4001)
  await pass(1.5)
  const second = await connectLive()

  expect(second.token).toBe('Bearer token-2')
  expect(server.to('POST /auth/refresh')).toHaveLength(2)
})

test('the connection ends with the page', async () => {
  signedIn({ [GET]: always(battle) })
  await openBattle()
  await connectLive()

  cleanup()

  await waitFor(() => expect(openSockets()).toHaveLength(0))
  await pass(20)
  expect(FakeSocket.all).toHaveLength(1)
})

// ---- Code

test('runs code on the public tests', async () => {
  const outcome = { verdict: 'PASSED', answer: '[0,1]', printed: '', error: null }
  const server = signedIn({
    [GET]: always(battle),
    [RUN]: [200, { verdict: 'ACCEPTED', compilerMessage: null, tests: [outcome, outcome] }],
  })
  await openBattle('mine')

  await user().click(button('Run'))

  expect(await tests().findByText(/^All public tests passed/)).toBeInTheDocument()
  expect(server.to(RUN).map((request) => request.body)).toEqual([{ sourceCode: 'mine' }])
  expect(button('Submit')).toHaveAttribute('aria-disabled', 'false')
})

test('submitting does not wait for a slow run', async () => {
  const server = signedIn({
    [GET]: always(battle),
    [RUN]: () => new Promise((resolve) => setTimeout(() => resolve(problem(503, 'Too late')), 2000)),
    [SUBMIT]: always(() => battle({ revision: 6, work: work(submission('QUEUED')) })),
  })
  await openBattle('mine')
  await user().click(button('Run'))
  await user().click(button('Running…'))
  expect(server.to(RUN)).toHaveLength(1)

  await user().click(button('Submit'))

  expect(await tests().findByText('Checking your code with all tests…')).toBeInTheDocument()
  await pass(3)
  expect(screen.queryByText('Too late')).not.toBeInTheDocument()
  expect(server.to(SUBMIT)).toHaveLength(1)
})

test('sends code, waits for the verdict and then for the pause', async () => {
  const server = signedIn({
    [GET]: always(battle),
    [SUBMIT]: always(() =>
      battle({ revision: 6, you: { ...YOU, attempts: [attempt(100)] }, work: work(submission('QUEUED')) }),
    ),
  })
  await openBattle('mine')
  const socket = await connectLive()

  await user().dblClick(button('Submit'))
  expect(await tests().findByText('Checking your code with all tests…')).toBeInTheDocument()
  expect(button('Checking…')).toHaveAttribute('aria-disabled', 'true')
  expect(button('Run')).toHaveAttribute('aria-disabled', 'true')
  expect(screen.getByText('19 submissions left')).toBeInTheDocument()

  const verdict = battle({
    revision: 7,
    you: { ...YOU, attempts: [attempt(100, 3)] },
    work: work(submission('WRONG_ANSWER', [true, true, true, false]), 8),
  })
  await socket.push(verdict)
  expect(tests().getByText(/^Wrong answer: 3 of 4 tests passed/)).toBeInTheDocument()
  expect(within(screen.getByRole('list', { name: 'All tests' })).getAllByText('Not passed')).toHaveLength(1)
  expect(progress('Asha R.')).toHaveAttribute('aria-valuenow', '3')
  expect(button('Run')).toHaveAttribute('aria-disabled', 'false')

  // The pause between two submissions
  expect(button('Wait 8 s')).toHaveAttribute('aria-disabled', 'true')
  await user().click(button('Wait 8 s'))
  await pass(8.3)
  expect(button('Submit')).toHaveAttribute('aria-disabled', 'false')
  expect(server.to(SUBMIT)).toHaveLength(1)
  expect(server.to(SUBMIT)[0].body).toEqual({ sourceCode: 'mine' })
  expect(server.to(SUBMIT)[0].idempotencyKey).toMatch(/^[0-9a-f-]{36}$/)
})

test('Ctrl and Enter submit once, however long they are held', async () => {
  const server = signedIn({
    [GET]: always(battle),
    [SUBMIT]: problem(409, 'You have sent exactly this code before.'),
  })
  await openBattle('mine')
  const field = await editor()

  // false means that the editor does not get the key, so it adds no line
  expect(fireEvent.keyDown(field, { key: 'Enter', ctrlKey: true })).toBe(false)
  expect(await tests().findByText('You have sent exactly this code before.')).toBeInTheDocument()
  expect(fireEvent.keyDown(field, { key: 'Enter', ctrlKey: true, repeat: true })).toBe(false)
  await pass(1)
  expect(server.to(SUBMIT)).toHaveLength(1)

  fireEvent.keyDown(field, { key: 'Enter', ctrlKey: true })
  await pass(1)
  expect(server.to(SUBMIT)).toHaveLength(2)
})

test('code is sent again when the connection was lost, but it counts once', async () => {
  let answer = () => NO_ANSWER
  const server = signedIn({ [GET]: always(battle), [SUBMIT]: () => answer() })
  await openBattle('mine')

  await user().click(button('Submit'))
  expect(await tests().findByText('No connection. We keep trying to send your code.')).toBeInTheDocument()
  expect(button('Sending…')).toHaveAttribute('aria-disabled', 'true')
  // A restart of the server takes most of a minute
  await pass(60)
  answer = () => [502, '']
  await pass(1.1)
  answer = always(() => battle({ revision: 6, work: work(submission('QUEUED')) }))
  await pass(1.1)

  expect(await tests().findByText('Checking your code with all tests…')).toBeInTheDocument()
  const keys = server.to(SUBMIT).map((request) => request.idempotencyKey)
  expect(keys.length).toBeGreaterThan(50)
  expect(new Set(keys).size).toBe(1)
})

test('after two minutes without an answer, the player decides', async () => {
  const server = signedIn({ [GET]: always(battle), [SUBMIT]: () => NO_ANSWER })
  await openBattle('mine')
  await user().click(button('Submit'))

  await pass(122)
  expect(tests().getByText(/^The server cannot be reached/)).toBeInTheDocument()
  const sent = server.to(SUBMIT).length
  await pass(5)
  expect(server.to(SUBMIT)).toHaveLength(sent)
  await user().click(button('Submit'))
  expect(server.to(SUBMIT)).toHaveLength(sent + 1)
})

test('a refusal says why and is not repeated', async () => {
  const reason = 'You have sent exactly this code before.'
  const server = signedIn({ [GET]: always(battle), [SUBMIT]: problem(409, reason) })
  await openBattle('mine')

  await user().click(button('Submit'))
  expect(await tests().findByText(reason)).toBeInTheDocument()
  await pass(3)

  expect(server.to(SUBMIT)).toHaveLength(1)
  expect(button('Submit')).toHaveAttribute('aria-disabled', 'false')
})

test('better code can be sent while the sandbox is slow', async () => {
  const slow = battle({ work: work(submission('QUEUED'), -1) })
  const server = signedIn({
    [GET]: always(() => slow),
    [SUBMIT]: always(() => battle({ revision: 6, work: work(submission('QUEUED')) })),
  })
  await openBattle('better')

  await user().click(button('Submit'))

  expect(await screen.findByRole('button', { name: 'Checking…' })).toHaveAttribute('aria-disabled', 'true')
  expect(server.to(SUBMIT)[0].body).toEqual({ sourceCode: 'better' })
})

test('a verdict that arrives after a run is shown', async () => {
  const last = submission('QUEUED')
  const outcome = { verdict: 'PASSED', answer: '[0,1]', printed: '', error: null }
  signedIn({
    [GET]: always(() => battle({ work: work(last, -1) })),
    [RUN]: [200, { verdict: 'ACCEPTED', compilerMessage: null, tests: [outcome, outcome] }],
  })
  await openBattle('mine')
  const socket = await connectLive()
  expect(tests().getByText(/^This takes longer than usual/)).toBeInTheDocument()

  await user().click(button('Run'))
  expect(await tests().findByText(/^All public tests passed/)).toBeInTheDocument()
  await socket.push(battle({ revision: 6, work: work(submission('ACCEPTED', [true, true, true, true]), -1) }))

  expect(tests().getByText('Accepted! Your code passed all 4 tests.')).toBeInTheDocument()
})

test('after a reload, the code and the last verdict are still there', async () => {
  signedIn({ [GET]: always(() => battle({ work: work(submission('WRONG_ANSWER', [true, false, true, false])) })) })
  await openBattle('mine')
  cleanup()

  await openBattle()

  expect(await editor()).toHaveValue('mine')
  expect(tests().getByText(/^Wrong answer: 2 of 4 tests passed/)).toBeInTheDocument()
  expect(tests().queryByText('Your code has changed since then.')).not.toBeInTheDocument()
})

test('code of older battles is deleted, code from practice is not', async () => {
  localStorage.setItem('code-royale:code:Asha:battle:old', 'old')
  localStorage.setItem('code-royale:code:Asha:power-pair', 'practice')
  localStorage.setItem('code-royale:code:Ben:battle:old', 'not mine')
  signedIn({ [GET]: always(battle) })
  await openBattle('mine')

  expect({ ...localStorage }).toEqual({
    'code-royale:code:Asha:battle:b1': 'mine',
    'code-royale:code:Asha:power-pair': 'practice',
    'code-royale:code:Ben:battle:old': 'not mine',
  })
})

// ---- The end

test('the last minute looks different', async () => {
  deadlineAt = inSeconds(62)
  signedIn({ [GET]: always(battle) })
  await openBattle()
  expect(screen.getByRole('timer')).toHaveTextContent('01:02')
  expect(screen.getByRole('timer')).not.toHaveClass('room__clock--short')

  await pass(3)
  expect(screen.getByRole('timer')).toHaveTextContent('00:59')
  expect(screen.getByRole('timer')).toHaveClass('room__clock--short')
  expect(screen.getByText('Last minute')).toBeInTheDocument()
  expect(document.title).toBe('00:59 | Code Royale')
})

test('at the deadline the last code is checked, and then the battle is over', async () => {
  deadlineAt = inSeconds(2)
  const isLate = () => Date.parse(inSeconds(0)) >= Date.parse(deadlineAt)
  const over = { you: { ...YOU, attempts: [attempt(101, 4)] }, endedAt: deadlineAt }
  signedIn({ [GET]: always(() => (isLate() ? battle({ ...over, revision: 6, status: 'EVALUATING' }) : battle())) })
  await openBattle('mine')
  const socket = await connectLive()

  await pass(2.3)
  expect(screen.getByRole('heading', { name: 'The battle is over' })).toHaveFocus()
  expect(screen.getByText('The last code is still being checked…')).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Back to the arena' })).not.toBeInTheDocument()

  await socket.push(ended({}, over))
  expect(screen.getByRole('heading', { name: 'Victory' })).toBeInTheDocument()
  expect(within(screen.getByRole('region', { name: 'You' })).getByText('4 of 4 tests passed')).toBeInTheDocument()
  expect(within(screen.getByRole('region', { name: 'Opponent' })).getByText('0 of 4 tests passed')).toBeInTheDocument()

  // Whoever wants to continue starts with the code from the battle
  await user().click(screen.getByRole('link', { name: 'Practise this question' }))
  expect(currentPath()).toBe('/practice/power-pair')
  await waitFor(() => expect(listensToBattles()).toBe(false))
  // The notifications still need it
  expect(openSockets()).toEqual([socket])
  expect(localStorage.getItem('code-royale:code:Asha:power-pair')).toBe('mine')
})

test('after the battle, code from practice is never overwritten', async () => {
  localStorage.setItem('code-royale:code:Asha:power-pair', 'practice')
  localStorage.setItem('code-royale:code:Asha:battle:b1', 'battle')
  signedIn({ [GET]: always(() => battle({ status: 'COMPLETED', endedAt: inSeconds(-5) })) })
  open(`/battle/${ID}`)

  await user().click(await screen.findByRole('link', { name: 'Practise this question' }))

  expect(currentPath()).toBe('/practice/power-pair')
  expect(localStorage.getItem('code-royale:code:Asha:power-pair')).toBe('practice')
})

test('surrender asks first', async () => {
  const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  const server = signedIn({
    [GET]: always(battle),
    [`POST /battles/${ID}/surrender`]: always(() =>
      ended({ outcome: 'LOSS', endReason: 'SURRENDER' }, { you: { ...YOU, state: 'SURRENDERED' } }),
    ),
  })
  await openBattle()

  await user().click(button('Surrender'))
  expect(confirm).toHaveBeenCalledWith('Surrender? Then Chen wins this battle.')
  expect(server.to(`POST /battles/${ID}/surrender`)).toHaveLength(0)
  await user().click(button('Surrender'))

  expect(await screen.findByRole('heading', { name: 'Defeat' })).toBeInTheDocument()
  expect(screen.getByText('You surrendered.')).toBeInTheDocument()
})

const SOLVED = score(800, 50, 80)
const HALF = score(400, 0, 0)
const NOTHING = score(0, 0, 0)
const DEADLINE = 'DEADLINE'

test.each([
  ['Victory', 'You solved it, and Chen can no longer catch up.', {}],
  ['Defeat', 'Chen solved it, and you can no longer catch up.', { outcome: 'LOSS', you: HALF, opponent: SOLVED }],
  ['Victory', 'Both of you solved it, and you have more points.', { opponent: SOLVED }],
  ['Defeat', 'Both of you solved it, and Chen has more points.', { outcome: 'LOSS', you: SOLVED, opponent: score(800, 72, 80) }],
  ['Victory', 'You both have the same points, but your solution arrived first.', { you: SOLVED, opponent: SOLVED }],
  ['Defeat', 'You both have the same points, but the solution of Chen arrived first.', { outcome: 'LOSS', you: SOLVED, opponent: SOLVED }],
  ['Victory', 'Time is up, and you have more points.', { endReason: DEADLINE, you: HALF, opponent: NOTHING }],
  ['Defeat', 'Time is up, and Chen has more points.', { outcome: 'LOSS', endReason: DEADLINE, you: NOTHING, opponent: HALF }],
  ['Draw', 'Time is up, and nobody has passed a test.', { outcome: 'DRAW', endReason: DEADLINE, you: NOTHING, opponent: NOTHING }],
  ['Draw', 'Time is up, and you both have the same points.', { outcome: 'DRAW', endReason: DEADLINE, you: HALF, opponent: HALF }],
  ['Draw', 'All submissions are used up, and you both have the same points.', { outcome: 'DRAW', you: HALF, opponent: HALF }],
  ['Victory', 'Chen surrendered.', { endReason: 'SURRENDER', you: HALF, opponent: SOLVED }],
])('the result says: %s. %s', async (title, text, result) => {
  signedIn({ [GET]: always(() => ended(result)) })
  open(`/battle/${ID}`)

  expect(await screen.findByRole('heading', { name: title })).toBeInTheDocument()
  expect(screen.getByText(text)).toBeInTheDocument()
  await waitFor(() => expect(document.title).toBe(`${title} | Code Royale`))
  expect(screen.getByRole('link', { name: 'Back to the arena' })).toBeInTheDocument()
})

/** Without a result there are no points, no rewards and no wrong promise. */
test.each([
  ['This battle does not count', /^The sandbox that checks code failed/, { status: 'VOID' }],
  ['You won', 'Chen surrendered.', { opponent: { ...CHEN, state: 'SURRENDERED' } }],
  ['You surrendered', 'Chen won this battle.', { you: { ...YOU, state: 'SURRENDERED' } }],
  ['The battle is over', 'It took place before there were points, so nobody has won.', {}],
])('a battle without a result says: %s', async (title, text, changes) => {
  signedIn({ [GET]: always(() => ended({}, { result: null, ...changes })) })
  open(`/battle/${ID}`)

  expect(await screen.findByRole('heading', { name: title })).toBeInTheDocument()
  expect(screen.getByText(text)).toBeInTheDocument()
  expect(screen.queryByRole('table')).not.toBeInTheDocument()
  expect(screen.queryByText('Rating')).not.toBeInTheDocument()
  expect(button('Rematch')).toBeInTheDocument()
})

test('the result shows where the points come from and what they change', async () => {
  const result = {
    you: score(800, 72, 80, 1084, 1101),
    opponent: score(640, 0, 0, 1102, 1085),
    reward: reward([['BATTLE', null, 150]]),
  }
  signedIn({ [GET]: always(() => ended(result)) })
  open(`/battle/${ID}`)

  expect(await screen.findByText('952 : 640')).toBeInTheDocument()
  const rows = within(screen.getByRole('table', { name: 'Points' })).getAllByRole('row')
  expect(rows.map((row) => row.textContent)).toEqual([
    'YouChen',
    '800Correctness of 800640',
    '72Time of 1200',
    '80Efficiency of 800',
  ])
  expect(screen.getByText('+150')).toBeInTheDocument()
  expect(screen.queryByText('Battle')).not.toBeInTheDocument()
  expect(screen.getByText('(+17)').closest('dd')).toHaveTextContent('1084 → 1101 (+17)')
})

test.each([
  [1000, 984, '(−16)'],
  [1000, 1000, '(no change)'],
])('a rating that goes from %i to %i', async (before, after, text) => {
  signedIn({ [GET]: always(() => ended({ you: score(400, 0, 0, before, after) })) })
  open(`/battle/${ID}`)

  expect(await screen.findByText(text)).toBeInTheDocument()
  expect(screen.getByText('+0')).not.toHaveClass('rewards__xp')
})

test('a battle that was only for fun says so', async () => {
  signedIn({ [GET]: always(() => ended({})) })
  open(`/battle/${ID}`)

  expect(await screen.findByText(/You and Chen have already played three battles within 24 hours/)).toBeInTheDocument()
  expect(screen.queryByText('Rating')).not.toBeInTheDocument()
  expect(screen.queryByText('XP')).not.toBeInTheDocument()
})

test('also a battle for fun can bring the daily bonus', async () => {
  signedIn({ [GET]: always(() => ended({ reward: reward([['DAILY', null, 20]]) })) })
  open(`/battle/${ID}`)

  expect(await screen.findByText(/This one was only for fun/)).toBeInTheDocument()
  expect(screen.getByText('+20')).toHaveClass('rewards__xp')
  expect(screen.getByText('Daily bonus').closest('li')).toHaveTextContent('Daily bonus +20 XP')
})

test('everything that a battle has brought is explained', async () => {
  const lines = [['BATTLE', null, 100], ['DAILY', null, 10], ['ACHIEVEMENT', 'Flawless', 100]]
  signedIn({ [GET]: always(() => ended({ reward: reward(lines, { newLevel: 3 }) })) })
  open(`/battle/${ID}`)

  const list = (await screen.findByText('Daily bonus')).closest('ul')
  expect(within(list).getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'Battle +100 XP',
    'Daily bonus +10 XP',
    'Achievement: Flawless +100 XP',
    'You are now level 3',
  ])
  expect(screen.getByText('+210')).toBeInTheDocument()
})

test('a new rank is celebrated on the result page, but never during the battle', async () => {
  const best = reward([['BATTLE', null, 100]], { newLevel: 5, newRank: 'APPRENTICE' })
  const news = { unread: 1, items: [{ id: 7, type: 'REWARD', payload: { battleId: 'b0', reward: best }, createdAt: inSeconds(0), read: false }], serverTime: inSeconds(5) }
  const server = signedIn({ [GET]: always(battle) })
  await openBattle('mine')
  const socket = await connectLive()
  await waitFor(() => expect(server.to('GET /notifications').length).toBeGreaterThan(1))

  await socket.push(news, NOTIFICATIONS)
  await pass(0.1)
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.queryByText('+100 XP')).not.toBeInTheDocument()

  await socket.push(ended({ reward: best }))
  const dialog = within(screen.getByRole('dialog', { name: 'Apprentice' }))
  await user().click(dialog.getByRole('button', { name: 'Continue' }))
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.getByText('Your new rank: Apprentice')).toBeInTheDocument()

  // The arena must not show the same things once more
  await user().click(screen.getByRole('link', { name: 'Back to the arena' }))
  expect(await screen.findByRole('button', { name: 'Notifications, 1 new' })).toBeInTheDocument()
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(screen.queryByText('+100 XP')).not.toBeInTheDocument()
})

test('the numbers at the top are right after a battle, also without a live connection', async () => {
  let xp = 90
  const server = signedIn({
    [GET]: always(() => (xp === 90 ? battle() : ended({}))),
    'GET /users/me/progress': always(() => progressOf({ xp })),
  })
  await openBattle()
  const before = server.to('GET /users/me/progress').length
  xp = 190
  await pass(1.2)

  await user().click(await screen.findByRole('link', { name: 'Back to the arena' }))
  expect(await screen.findByRole('link', { name: /190 XP, achievements$/ })).toBeInTheDocument()
  expect(server.to('GET /users/me/progress')).toHaveLength(before + 1)
})

// ---- Solved, but not over yet

test('whoever has solved it waits, and sees when they are safe', async () => {
  const solved = { you: { ...YOU, attempts: [attempt(50, 4)] } }
  signedIn({ [GET]: always(() => battle(solved)) })
  await openBattle('mine')
  const socket = await connectLive()
  expect(screen.getByText('You have solved it! Chen can still find a better solution until the time is up.')).toBeInTheDocument()
  expect(button('Solved')).toHaveAttribute('aria-disabled', 'true')
  expect(button('Run')).toHaveAttribute('aria-disabled', 'false')
  expect(screen.queryByText(/submissions left/)).not.toBeInTheDocument()
  expect(screen.queryByText(/submits\./)).not.toBeInTheDocument()

  await socket.push(battle({ ...solved, revision: 6, clinchedAt: inSeconds(90) }))
  expect(screen.getByRole('timer')).toHaveTextContent('01:30')
  expect(screen.getByText(/^You have solved it! You win if Chen finds no better solution/)).toBeInTheDocument()
})

test('whoever is behind sees how long they can still win', async () => {
  const behind = { opponent: { ...CHEN, attempts: [attempt(50, 4)] } }
  signedIn({ [GET]: always(() => battle(behind)) })
  await openBattle('mine')
  const socket = await connectLive()
  expect(screen.getByText('Chen has solved it, but you can still win with a better solution.')).toBeInTheDocument()
  expect(button('Submit')).toHaveAttribute('aria-disabled', 'false')

  await socket.push(battle({ ...behind, revision: 6, clinchedAt: inSeconds(90) }))
  expect(screen.getByRole('timer')).toHaveTextContent('01:30')
  expect(screen.getByText('Chen has solved it. The clock now shows how long you can still win.')).toBeInTheDocument()
})

test('when nobody can catch up any more, the page asks for the result at once', async () => {
  const clinchedAt = inSeconds(2)
  const isSafe = () => Date.parse(inSeconds(0)) >= Date.parse(clinchedAt)
  signedIn({ [GET]: always(() => (isSafe() ? ended({}, { clinchedAt }) : battle({ clinchedAt }))) })
  await openBattle()
  await connectLive()

  await pass(1.5)
  expect(screen.queryByRole('heading', { name: 'Victory' })).not.toBeInTheDocument()
  await pass(0.8)
  expect(screen.getByRole('heading', { name: 'Victory' })).toBeInTheDocument()
})

// ---- Rematch

const REMATCH = `POST /battles/${ID}/rematch`
const lobby = (changes) =>
  battle({ id: 'b2', revision: 1, matchType: 'FRIEND', status: 'WAITING', inviteCode: 'ABC234', question: null, work: null, startsAt: null, deadlineAt: null, opponent: null, expiresAt: inSeconds(600), ...changes })

test('a rematch opens a lobby, however often it is clicked', async () => {
  const server = signedIn({
    [GET]: always(() => ended({})),
    [REMATCH]: always(lobby),
    'GET /battles/current': always(lobby),
    'GET /challenges/ABC234': problem(404, 'There is no open lobby with this code.'),
  })
  open(`/battle/${ID}`)

  const rematch = await screen.findByRole('button', { name: 'Rematch' })
  fireEvent.click(rematch)
  fireEvent.click(rematch)

  await waitFor(() => expect(currentPath()).toBe('/battle/lobby/ABC234'))
  expect(server.to(REMATCH)).toHaveLength(1)
})

test('the offer of the opponent arrives without a reload', async () => {
  signedIn({ [GET]: always(() => ended({})) })
  open(`/battle/${ID}`)
  await screen.findByRole('button', { name: 'Rematch' })
  const socket = await connectLive()
  expect(screen.queryByText('Chen wants to play again.')).not.toBeInTheDocument()

  await socket.push(ended({}, { revision: 8, rematchOffered: true }))

  expect(button('Accept the rematch')).toBeInTheDocument()
  expect(screen.getByText('Chen wants to play again.')).toBeInTheDocument()
})

test('a refused rematch is explained and can be tried again', async () => {
  const server = signedIn({
    [GET]: always(() => ended({})),
    [REMATCH]: problem(409, 'You are in another battle. Finish it first.'),
  })
  open(`/battle/${ID}`)

  await user().click(await screen.findByRole('button', { name: 'Rematch' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('You are in another battle. Finish it first.')
  await user().click(button('Rematch'))
  await waitFor(() => expect(server.to(REMATCH)).toHaveLength(2))
})

test('the arena leads back to a running battle', async () => {
  signedIn({ 'GET /battles/current': always(battle), [GET]: always(battle) })
  open('/arena')

  expect(await screen.findByText('Your battle against Chen is running!')).toBeInTheDocument()
  await user().click(screen.getByRole('link', { name: 'Go there' }))
  expect(await editor()).toBeInTheDocument()
  expect(currentPath()).toBe(`/battle/${ID}`)
})
