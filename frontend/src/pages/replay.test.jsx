import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'

import { ASHA, fakeServer, problem, session } from '../test/fakeServer.js'
import { currentPath, open } from '../test/open.jsx'

const at = (second) => new Date(Date.parse('2026-12-28T10:00:00Z') + second * 1000).toISOString()
const code = (second, status, testsPassed, points, sourceCode) => ({
  receivedAt: at(second),
  status,
  testsPassed,
  testsTotal: 10,
  runtimeMs: 100,
  points,
  sourceCode,
})
const REPLAY = {
  id: 'b1',
  matchType: 'COMPUTER',
  difficulty: 'EASY',
  question: 'power-pair',
  questionTitle: 'Power pair',
  startsAt: at(0),
  endedAt: at(200),
  deadlineAt: at(600),
  outcome: 'WIN',
  endReason: 'CLINCHED',
  you: {
    username: 'Asha',
    displayName: 'Asha R.',
    avatarKey: 'gem',
    points: 950,
    codes: [
      code(60, 'WRONG_ANSWER', 4, 320, 'class Solution {\n  int one;\n}'),
      code(200, 'ACCEPTED', 10, 950, 'class Solution {\n  int two;\n}'),
    ],
  },
  opponent: {
    username: 'Royale-Bot',
    displayName: 'Royale Bot',
    avatarKey: 'robot',
    points: 320,
    codes: [code(100, 'COMPILE_ERROR', 0, 0, 'class Solution { <b>oops</b> }')],
  },
}

const signedIn = (routes) =>
  fakeServer({ 'POST /auth/refresh': session(ASHA), 'GET /battles/b1/replay': [200, REPLAY], ...routes })
const user = () => userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
const pass = (seconds) => act(() => vi.advanceTimersByTimeAsync(seconds * 1000))

const side = (name) => within(screen.getByRole('region', { name }))
const codeOf = (name) => screen.queryByRole('region', { name: `Code of ${name}` })?.textContent
const slider = () => screen.getByRole('slider', { name: 'Time in the battle' })
const press = (name) => user().click(screen.getByRole('button', { name }))

beforeEach(() => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
})

afterEach(() => {
  vi.useRealTimers()
})

async function openReplay(routes) {
  const server = signedIn(routes)
  open('/battle/b1/replay')
  await screen.findByRole('heading', { name: 'Power pair' })
  return server
}

test('starts with what both have written in the end', async () => {
  await openReplay()

  expect(screen.getByText('Victory against Royale Bot, 950 : 320')).toBeInTheDocument()
  expect(side('You').getByText('Code 2 of 2')).toBeInTheDocument()
  expect(side('You').getByText(/Sent at 03:20: accepted, 10 of 10 tests/)).toBeInTheDocument()
  expect(codeOf('You')).toBe('class Solution {\n  int two;\n}\n')
  expect(side('Royale Bot').getByText(/Sent at 01:40: does not compile/)).toBeInTheDocument()
  // Code of other people is only text
  expect(codeOf('Royale Bot')).toBe('class Solution { <b>oops</b> }\n')
  expect(slider()).toHaveAttribute('aria-valuetext', '03:20')
  await waitFor(() => expect(document.title).toBe('Replay: Power pair | Code Royale'))
})

test('marks the lines that changed', async () => {
  await openReplay()

  const marked = () =>
    [...document.querySelectorAll('.java__line--new')].map((line) => line.textContent.trim())
  expect(marked()).toEqual(['int two;'])

  await press('Previous step')
  await press('Previous step')
  expect(side('You').getByText('Code 1 of 2')).toBeInTheDocument()
  expect(marked()).toEqual([])
})

test('goes from step to step', async () => {
  await openReplay()

  await press('Previous step')
  expect(slider()).toHaveAttribute('aria-valuetext', '01:40')
  expect(side('You').getByText('320')).toBeInTheDocument()
  await press('Previous step')
  expect(side('Royale Bot').getByText('Has not sent any code yet')).toBeInTheDocument()
  expect(codeOf('Royale Bot')).toBeUndefined()
  await press('Previous step')
  expect(slider()).toHaveAttribute('aria-valuetext', '00:00')
  expect(screen.getByRole('button', { name: 'Previous step' })).toHaveAttribute('aria-disabled', 'true')
  await press('Previous step')

  fireEvent.keyDown(slider(), { key: 'ArrowRight' })
  expect(slider()).toHaveAttribute('aria-valuetext', '01:00')
  fireEvent.keyDown(slider(), { key: 'ArrowLeft' })
  expect(slider()).toHaveAttribute('aria-valuetext', '00:00')
})

test('plays the battle from the start, and stops at the end', async () => {
  await openReplay()

  await press('Play')
  expect(side('You').getByText('Has not sent any code yet')).toBeInTheDocument()
  await pass(7)
  expect(side('You').getByText('Code 1 of 2')).toBeInTheDocument()

  await press('Pause')
  const stopped = slider().value
  await pass(3)
  expect(slider().value).toBe(stopped)

  await press('Play')
  await pass(14)
  expect(side('You').getByText('Code 2 of 2')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Play' })).toBeInTheDocument()
})

test('a click in the chart goes to that moment', async () => {
  await openReplay()

  await press('Play')
  await press('01:00, You: wrong answer, 4 of 10 tests, 320 points')

  expect(slider()).toHaveAttribute('aria-valuetext', '01:00')
  expect(screen.getByRole('button', { name: 'Play' })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '01:40, Royale Bot: does not compile, 0 points' })).toBeInTheDocument()
})

test('somebody who sent nothing has no code to show', async () => {
  await openReplay({
    'GET /battles/b1/replay': [200, { ...REPLAY, opponent: { ...REPLAY.opponent, points: 0, codes: [] } }],
  })

  expect(side('Royale Bot').getByText('Sent no code in this battle')).toBeInTheDocument()
})

test('explains why there is no replay', async () => {
  signedIn({ 'GET /battles/b1/replay': problem(409, 'Only battles with a result have a replay.') })
  open('/battle/b1/replay')

  expect(await screen.findByRole('heading', { name: 'No replay to show' })).toBeInTheDocument()
  expect(screen.getByRole('alert')).toHaveTextContent('Only battles with a result have a replay.')
})

const finished = (id, changes) => ({
  id,
  matchType: 'RANDOM',
  difficulty: 'EASY',
  questionTitle: 'Power pair',
  completedAt: '2026-12-28T10:00:00Z',
  outcome: 'WIN',
  points: 950,
  opponentPoints: 320,
  ratingChange: 16,
  opponentUsername: 'Ben',
  opponentName: 'Ben',
  opponentAvatarKey: 'bolt',
  ...changes,
})

test('the arena lists the last battles', async () => {
  signedIn({
    'GET /battles/current': [204, ''],
    'GET /players/Asha': [200, ASHA],
    'GET /battles': [
      200,
      [
        finished('b1'),
        finished('b2', { outcome: 'LOSS', ratingChange: -14 }),
        finished('b3', { outcome: 'DRAW', ratingChange: 0 }),
        finished('b4', { ratingChange: null }),
        finished('b5', { matchType: 'COMPUTER', ratingChange: null, opponentName: 'Royale Bot' }),
      ],
    ],
  })
  open('/arena')
  await screen.findByRole('heading', { name: 'Your last battles' })

  const lines = within(document.querySelector('.last-battles')).getAllByRole('listitem')
  expect(lines[0]).toHaveTextContent('Victory against Ben')
  expect(lines[0]).toHaveTextContent('950 : 320')
  expect(lines.map((line) => line.querySelector('.last-battles__points span').textContent)).toEqual([
    'Rating +16',
    'Rating −14',
    'Rating +0',
    'Just for fun',
    'Practice',
  ])

  await user().click(screen.getAllByRole('link', { name: 'Replay of Power pair against Ben' })[0])
  await waitFor(() => expect(currentPath()).toBe('/battle/b1/replay'))
})
