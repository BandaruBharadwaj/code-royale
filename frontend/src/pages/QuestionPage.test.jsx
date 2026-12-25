import { cleanup, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'

import { createEditor } from '../test/fakeEditor.js'
import { ASHA, fakeServer, problem, session } from '../test/fakeServer.js'
import { open } from '../test/open.jsx'

const START = 'class Solution {\n}\n'
const QUESTION = {
  slug: 'power-pair',
  title: 'Power pair',
  difficulty: 'EASY',
  topic: 'HASH_MAPS',
  statement: 'Add up to `target`.\n\n- Two <b>different</b> players\n- Use `powers[i]`\n\nThe end.',
  starterCode: START,
  timeLimitMs: 2000,
  examples: [
    { arguments: [{ name: 'powers', value: '[2,7]' }, { name: 'target', value: '9' }], expected: '[0,1]' },
    { arguments: [{ name: 'powers', value: '[4,4]' }, { name: 'target', value: '8' }], expected: '[1,0]' },
  ],
  hiddenTests: 7,
}

const serve = (user = ASHA, question = QUESTION) =>
  fakeServer({ 'POST /auth/refresh': session(user), 'GET /questions/power-pair': [200, question] })

const editor = () => screen.findByRole('textbox', { name: 'Your solution' })

test('a question shows its text, its public tests and how many are hidden', async () => {
  serve()
  open('/practice/power-pair')

  const question = within(await screen.findByRole('region', { name: 'Question' }))
  expect(question.getByRole('heading', { level: 1 })).toHaveTextContent('Power pair')
  expect(question.getByText('Easy')).toBeInTheDocument()
  expect(question.getAllByRole('listitem').map((item) => item.textContent)).toEqual([
    'Two <b>different</b> players',
    'Use powers[i]',
  ])
  expect(question.getByText('powers[i]').tagName).toBe('CODE')
  expect(question.getByText('The end.').tagName).toBe('P')

  const tests = within(screen.getByRole('region', { name: 'Tests' }))
  expect(tests.getByText('[4,4]')).toBeInTheDocument()
  expect(tests.getByText('[1,0]')).toBeInTheDocument()
  expect(tests.getByText(/^7 more tests are hidden/)).toBeInTheDocument()
  expect(tests.getByText(/cannot run your code yet/)).toBeInTheDocument()
  expect(await editor()).toHaveValue(START)
})

test('code is kept for every player until they start over', async () => {
  serve()
  open('/practice/power-pair')
  expect(screen.queryByText('Saved in this browser')).not.toBeInTheDocument()
  await userEvent.type(await editor(), '// mine')
  expect(screen.getByText('Saved in this browser')).toBeInTheDocument()
  cleanup()

  serve({ ...ASHA, username: 'Ben' })
  open('/practice/power-pair')
  expect(await editor()).toHaveValue(START)
  cleanup()

  serve()
  open('/practice/power-pair')
  expect(await editor()).toHaveValue(`${START}// mine`)

  const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  await userEvent.click(screen.getByRole('button', { name: 'Start over' }))
  expect(await editor()).toHaveValue(`${START}// mine`)
  await userEvent.click(screen.getByRole('button', { name: 'Start over' }))
  expect(await editor()).toHaveValue(START)
  expect(confirm).toHaveBeenCalledTimes(2)
  expect(localStorage).toHaveLength(0)
  expect(screen.queryByRole('button', { name: 'Start over' })).not.toBeInTheDocument()
})

test('a browser that saves nothing is not hidden from the player', async () => {
  vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
    throw new Error('forbidden')
  })
  vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
    throw new Error('forbidden')
  })
  serve()
  open('/practice/power-pair')

  await userEvent.type(await editor(), 'x')
  expect(screen.getByText(/^Not saved/)).toBeInTheDocument()
  expect(await editor()).toHaveValue(`${START}x`)
})

test('a simple editor steps in when the full one cannot be loaded', async () => {
  createEditor.mockImplementationOnce(() => {
    throw new Error('no internet')
  })
  serve()
  open('/practice/power-pair')

  expect(await screen.findByRole('alert')).toHaveTextContent('could not be loaded')
  await userEvent.type(await editor(), 'x')
  expect(localStorage.getItem('code-royale:code:Asha:power-pair')).toBe(`${START}x`)
})

test('small windows switch between question, code and tests', async () => {
  serve()
  open('/practice/power-pair')

  const code = await screen.findByRole('button', { name: 'Code' })
  expect(code).toHaveAttribute('aria-pressed', 'false')
  await userEvent.click(code)
  expect(code).toHaveAttribute('aria-pressed', 'true')
  expect(screen.getByRole('main')).toHaveAttribute('data-view', 'code')
})

test('an unknown question is explained', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /questions/nothing': problem(404, 'There is no question at this address.'),
  })
  open('/practice/nothing')

  expect(await screen.findByRole('alert')).toHaveTextContent('There is no question at this address.')
})
