import { act, cleanup, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, expect, test, vi } from 'vitest'

import { fakeServer, NO_ANSWER, problem, session } from '../test/fakeServer.js'
import { open } from '../test/open.jsx'

const RUN = 'POST /questions/power-pair/run'
const SUBMIT = 'POST /questions/power-pair/submissions'
const SHOW = 'GET /submissions/s1'
const START = 'class Solution {\n}\n'
const QUESTION = {
  slug: 'power-pair',
  title: 'Power pair',
  difficulty: 'EASY',
  topic: 'HASH_MAPS',
  statement: 'Add up to `target`.',
  starterCode: START,
  timeLimitMs: 2000,
  examples: [
    { arguments: [{ name: 'target', value: '9' }], expected: '[0,1]' },
    { arguments: [{ name: 'target', value: '8' }], expected: '[2,3]' },
  ],
  hiddenTests: 2,
}

const outcome = (verdict, more) => ({ verdict, answer: null, printed: '', error: null, millis: null, ...more })
const submission = (status, passed = [], more) => ({
  id: 's1',
  question: 'power-pair',
  status,
  receivedAt: '2026-12-25T10:00:00Z',
  compilerMessage: null,
  testsPassed: passed.filter(Boolean).length,
  testsTotal: passed.length,
  runtimeMs: 134,
  memoryKb: 42_000,
  tests: passed.map((each, index) => ({ hidden: index > 1, passed: each })),
  ...more,
})

async function solve(routes) {
  const server = fakeServer({
    'POST /auth/refresh': session(),
    'GET /questions/power-pair': [200, QUESTION],
    ...routes,
  })
  open('/practice/power-pair')
  await screen.findByRole('textbox', { name: 'Your solution' })
  return server
}

const button = (name) => screen.getByRole('button', { name })
const tests = () => within(screen.getByRole('region', { name: 'Tests' }))
const result = () => tests().getByRole('status')

afterEach(() => vi.useRealTimers())

test('Run shows what the code did in every public test', async () => {
  const outcomes = [
    outcome('PASSED', { answer: '[0,1]', printed: 'line 1\nline 2' }),
    outcome('RUNTIME_ERROR', { error: 'ArithmeticException: / by zero (line 3)' }),
  ]
  const server = await solve({ [RUN]: [200, { verdict: 'RUNTIME_ERROR', compilerMessage: null, tests: outcomes }] })
  await userEvent.type(screen.getByRole('textbox', { name: 'Your solution' }), '// mine')
  await userEvent.click(button('Run'))

  await waitFor(() => expect(result()).toHaveTextContent('Crashed: 1 of 2 public tests passed.'))
  expect(server.to(RUN)[0].body).toEqual({ sourceCode: `${START}// mine` })
  const [first, second] = tests().getAllByRole('listitem')
  expect(within(first).getByRole('heading')).toHaveTextContent('Test 1 Passed')
  expect(within(first).getAllByRole('definition').map((each) => each.textContent)).toEqual([
    '9',
    '[0,1]',
    '[0,1]',
    'line 1\nline 2',
  ])
  expect(within(second).getByRole('heading')).toHaveTextContent('Test 2 Crashed')
  expect(within(second).getByText('ArithmeticException: / by zero (line 3)')).toBeInTheDocument()
  expect(within(second).queryByText('yours')).not.toBeInTheDocument()
  // Phones show only one part of the page
  expect(screen.getByRole('main')).toHaveAttribute('data-view', 'tests')

  await userEvent.type(screen.getByRole('textbox', { name: 'Your solution' }), '!')
  expect(result()).toHaveTextContent('Your code has changed since then.')
})

test('Run points to Submit when all public tests pass', async () => {
  await solve({ [RUN]: [200, { verdict: 'ACCEPTED', compilerMessage: null, tests: [outcome('PASSED'), outcome('PASSED')] }] })
  await userEvent.click(button('Run'))

  await waitFor(() => expect(result()).toHaveTextContent('All public tests passed. Submit your code'))
})

test('the compiler is quoted', async () => {
  const compilerMessage = "Solution.java:2: error: ';' expected\n  int a = 1\n           ^"
  const notRun = [outcome('NOT_RUN'), outcome('NOT_RUN')]
  await solve({
    [RUN]: [200, { verdict: 'COMPILE_ERROR', compilerMessage, tests: notRun }],
    [SUBMIT]: [202, submission('COMPILE_ERROR', [false, false, false, false], { compilerMessage })],
  })
  for (const name of ['Run', 'Submit']) {
    await userEvent.click(button(name))
    await waitFor(() => expect(result()).toHaveTextContent('Your code does not compile.'))
    expect(tests().getByRole('region', { name: 'What the compiler says' }).textContent).toBe(compilerMessage)
    expect(screen.queryByRole('list', { name: 'All tests' })).not.toBeInTheDocument()
  }
})

test('Submit asks again until there is a verdict', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  let finish
  const server = await solve({
    [SUBMIT]: [202, submission('QUEUED')],
    [SHOW]: [[200, submission('RUNNING')], () => new Promise((resolve) => (finish = resolve))],
  })
  await userEvent.click(button('Submit'))

  expect(result()).toHaveTextContent('Checking your code with all tests…')
  expect(button('Checking…')).toHaveAttribute('aria-disabled', 'true')
  expect(button('Checking…')).toHaveFocus()
  await userEvent.click(button('Run'))
  await waitFor(() => expect(server.to(SHOW)).toHaveLength(2), { timeout: 5000 })
  await act(() => finish([200, submission('ACCEPTED', [true, true, true, true])]))

  await waitFor(() => expect(result()).toHaveTextContent('Accepted! Your code passed all 4 tests.'))
  expect(result()).toHaveTextContent('It used 0.13 seconds and 41 MB, including the start of Java.')
  const tiles = within(screen.getByRole('list', { name: 'All tests' })).getAllByRole('listitem')
  expect(tiles.map((tile) => tile.textContent)).toEqual([
    'Test 1 Passed',
    'Test 2 Passed',
    'Test 3 hidden Passed',
    'Test 4 hidden Passed',
  ])
  expect(server.to(SUBMIT)).toHaveLength(1)
  expect(button('Submit')).toHaveAttribute('aria-disabled', 'false')
  expect(server.to(RUN)).toHaveLength(0)
})

test('failed submissions tell what to do next', async () => {
  await solve({
    [SUBMIT]: [
      [202, submission('WRONG_ANSWER', [true, true, true, false])],
      [202, submission('TIME_LIMIT', [true, false, false, false])],
      [202, submission('SYSTEM_ERROR')],
    ],
  })
  await userEvent.click(button('Submit'))
  await waitFor(() => expect(result()).toHaveTextContent('Wrong answer: 3 of 4 tests passed. It works for the public tests'))
  expect(screen.getByRole('list', { name: 'All tests' })).toHaveTextContent('Test 4 hidden Not passed')

  await userEvent.click(button('Submit'))
  await waitFor(() => expect(result()).toHaveTextContent('Too slow: 1 of 4 tests passed. Run your code'))

  await userEvent.click(button('Submit'))
  await waitFor(() => expect(result()).toHaveTextContent('The sandbox failed, so your code was not checked.'))
  expect(screen.queryByRole('list', { name: 'All tests' })).not.toBeInTheDocument()
})

test('every click on Submit has its own key', async () => {
  const server = await solve({ [SUBMIT]: [202, submission('WRONG_ANSWER', [true, true, true, false])] })
  await userEvent.click(button('Submit'))
  await waitFor(() => expect(result()).toHaveTextContent('Wrong answer'))
  await userEvent.click(button('Submit'))
  await waitFor(() => expect(server.to(SUBMIT)).toHaveLength(2))

  const keys = server.to(SUBMIT).map((request) => request.idempotencyKey)
  expect(keys[0]).toMatch(/^[\da-f]{8}(-[\da-f]{4}){3}-[\da-f]{12}$/)
  expect(keys[1]).not.toBe(keys[0])
})

test('Ctrl+Enter submits once and adds no line', async () => {
  let finish
  const server = await solve({ [SUBMIT]: () => new Promise((resolve) => (finish = resolve)) })
  const editor = screen.getByRole('textbox', { name: 'Your solution' })
  await userEvent.click(editor)
  // The real editor writes a line when it gets this key
  const pressed = vi.fn()
  editor.addEventListener('keydown', (event) => pressed(event.key))
  await userEvent.keyboard('{Control>}{Enter}{Enter}{/Control}')
  await act(() => finish([202, submission('ACCEPTED', [true, true, true, true])]))

  await waitFor(() => expect(result()).toHaveTextContent('Accepted!'))
  expect(pressed).not.toHaveBeenCalledWith('Enter')
  expect(server.to(SUBMIT)).toHaveLength(1)
})

test('problems of the server are explained', async () => {
  await solve({
    [RUN]: [
      problem(503, 'The sandbox that runs code is not available. Your code is not the problem.'),
      problem(429, 'Your last code is still being checked.'),
      problem(400, 'Please check the marked fields.', { sourceCode: 'Send 1 to 50,000 characters of code' }),
      NO_ANSWER,
      problem(500, 'secret detail'),
    ],
  })
  for (const text of [
    'Your code is not the problem.',
    'Your last code is still being checked.',
    'Send 1 to 50,000 characters of code',
    'The server cannot be reached.',
    'Something went wrong on our side.',
  ]) {
    await userEvent.click(button('Run'))
    await waitFor(() => expect(result()).toHaveTextContent(text))
  }
})

test('leaving the page stops asking', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  const server = await solve({ [SUBMIT]: [202, submission('QUEUED')], [SHOW]: [200, submission('RUNNING')] })
  await userEvent.click(button('Submit'))
  await waitFor(() => expect(server.to(SHOW).length).toBeGreaterThan(0), { timeout: 5000 })
  cleanup()
  const before = server.to(SHOW).length
  await vi.advanceTimersByTimeAsync(5000)

  expect(server.to(SHOW).length).toBeLessThanOrEqual(before + 1)
})
