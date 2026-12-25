import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'

import { BOSS, fakeServer, problem, session } from '../test/fakeServer.js'
import { currentPath, open } from '../test/open.jsx'

const CONTENT = {
  slug: 'power-pair',
  title: 'Power pair',
  statement: 'Use `target`.',
  difficulty: 'EASY',
  topic: 'HASH_MAPS',
  methodName: 'findPair',
  returnType: 'int[]',
  parameters: [
    { name: 'powers', type: 'int[]' },
    { name: 'target', type: 'int' },
  ],
  battleMinutes: 10,
  timeLimitMs: 2000,
  referenceSolution: 'class Solution { }',
  tests: [
    { hidden: false, arguments: '[[2, 7], 9]', expected: '[0, 1]' },
    { hidden: true, arguments: '[[4, 4], 8]', expected: '[0, 1]' },
  ],
}
const question = (status, content = CONTENT, referenceTimeMs = 134) => [
  200,
  { id: 5, status, starterCode: 'code', referenceTimeMs, content },
]

const type = async (label, text) => {
  await userEvent.clear(screen.getByLabelText(label))
  await userEvent.click(screen.getByLabelText(label))
  await userEvent.paste(text)
}
const group = (name) => within(screen.getByRole('group', { name }))

test('players find no admin pages', async () => {
  const server = fakeServer({ 'POST /auth/refresh': session() })
  open('/admin/questions/5')

  expect(await screen.findByRole('heading', { name: 'There is no page here' })).toBeInTheDocument()
  expect(server.requests.filter((request) => request.name.includes('/admin'))).toHaveLength(0)
})

test('admins see every question with its status', async () => {
  fakeServer({
    'POST /auth/refresh': session(BOSS),
    'GET /admin/questions': [
      200,
      [{ id: 5, slug: 'power-pair', title: 'Power pair', difficulty: 'EASY', topic: 'HASH_MAPS', status: 'DRAFT', publicTests: 3, hiddenTests: 7 }],
    ],
  })
  open('/arena')
  await userEvent.click(await screen.findByRole('link', { name: 'Admin' }))

  expect(await screen.findByRole('row', { name: 'Power pair Draft Easy Hash maps 3 public, 7 hidden' })).toBeInTheDocument()
  expect(screen.getByRole('link', { name: 'Power pair' })).toHaveAttribute('href', '/admin/questions/5')
  expect(screen.getByRole('link', { name: 'New question' })).toHaveAttribute('href', '/admin/questions/new')
})

test('a new question is saved as a draft', async () => {
  const server = fakeServer({
    'POST /auth/refresh': session(BOSS),
    'POST /admin/questions': [201, { id: 5 }],
    'GET /admin/questions/5': question('DRAFT'),
  })
  open('/admin/questions/new')
  await screen.findByRole('heading', { name: 'New question' })

  await type('Title', 'Power pair')
  await type('Address', 'power-pair')
  await userEvent.selectOptions(screen.getByLabelText('Topic'), 'Hash maps')
  await type('Statement', 'Use `target`.')
  expect(group('Preview').getByText('target').tagName).toBe('CODE')
  await type('Method name', 'findPair')
  await userEvent.selectOptions(screen.getByLabelText('Returns'), 'int[]')
  await userEvent.click(screen.getByRole('button', { name: 'Add a parameter' }))
  await userEvent.type(group('Parameter 1').getByLabelText('Name'), 'powers')
  await userEvent.selectOptions(group('Parameter 1').getByLabelText('Type'), 'int[]')
  await userEvent.type(group('Parameter 2').getByLabelText('Name'), 'target')
  await type('Battle time in minutes', '10')
  for (const [index, test] of CONTENT.tests.entries()) {
    await userEvent.click(group(`Test ${index + 1}`).getByLabelText('Arguments'))
    await userEvent.paste(test.arguments)
    await userEvent.click(group(`Test ${index + 1}`).getByLabelText('Right answer'))
    await userEvent.paste(test.expected)
  }
  await userEvent.clear(await screen.findByRole('textbox', { name: 'Our solution' }))
  await userEvent.click(screen.getByRole('textbox', { name: 'Our solution' }))
  await userEvent.paste('class Solution { }')
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))

  expect(await screen.findByText('Saved as a draft')).toBeInTheDocument()
  expect(currentPath()).toBe('/admin/questions/5')
  expect(server.to('POST /admin/questions')[0].body).toEqual(CONTENT)
})

test('mistakes are shown where they were made', async () => {
  fakeServer({
    'POST /auth/refresh': session(BOSS),
    'GET /admin/questions/5': question('DRAFT'),
    'PUT /admin/questions/5': [
      problem(400, 'Please check the marked fields.', {
        'tests[1].arguments': 'The value for target is not a valid int',
        'parameters[0].name': 'Use a Java name that starts with a small letter',
      }),
      problem(400, 'Please check the marked fields.', { tests: 'Use at least one public and one hidden test' }),
    ],
  })
  open('/admin/questions/5')
  await userEvent.click(await screen.findByRole('button', { name: 'Save' }))

  const wrong = group('Test 2').getByLabelText('Arguments')
  await waitFor(() => expect(wrong).toHaveAccessibleDescription(/not a valid int/))
  expect(wrong).toHaveFocus()
  expect(group('Parameter 1').getByLabelText('Name')).toBeInvalid()
  expect(group('Test 1').getByLabelText('Arguments')).toBeValid()
  expect(screen.getByRole('alert')).toHaveTextContent('Not saved. Please check the marked fields.')

  await userEvent.click(screen.getByRole('button', { name: 'Remove test 2' }))
  expect(screen.queryByRole('group', { name: 'Test 2' })).not.toBeInTheDocument()
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))
  expect(await screen.findByText('Use at least one public and one hidden test')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Add a test' })).toHaveFocus()
})

test('publishing needs a solution that passes every test', async () => {
  const outcome = { answer: null, printed: '', error: null, millis: 3 }
  const passed = { ...outcome, verdict: 'PASSED', answer: '[0,1]' }
  const server = fakeServer({
    'POST /auth/refresh': session(BOSS),
    'GET /admin/questions/5': question('DRAFT', CONTENT, null),
    'PUT /admin/questions/5': question('DRAFT', CONTENT, null),
    'POST /admin/questions/5/verify': [
      problem(503, 'The sandbox that runs code is not available.'),
      [200, { verdict: 'COMPILE_ERROR', compilerMessage: "Solution.java:1: error: ';' expected", tests: [] }],
      [
        200,
        {
          verdict: 'WRONG_ANSWER',
          compilerMessage: null,
          tests: [passed, { ...outcome, verdict: 'WRONG_ANSWER', answer: '[1,0]' }],
        },
      ],
      [200, { verdict: 'ACCEPTED', compilerMessage: null, tests: [passed, passed], cpuMillis: 215 }],
    ],
  })
  open('/admin/questions/5')
  const check = () => userEvent.click(screen.getByRole('button', { name: 'Check our solution' }))
  expect(await screen.findByRole('button', { name: 'Publish' })).toBeDisabled()

  await check()
  expect(await screen.findByRole('alert')).toHaveTextContent('The sandbox that runs code is not available.')
  await check()
  expect(await screen.findByRole('region', { name: 'What the compiler says' })).toHaveTextContent("';' expected")
  await check()
  const failed = await screen.findByRole('alert', { name: 'Our solution failed' })
  await waitFor(() => expect(failed).toHaveTextContent('Wrong answer'))
  expect(within(failed).getAllByRole('heading', { level: 3 }).map((each) => each.textContent)).toEqual(['Test 2 Wrong answer'])
  expect(failed).toHaveTextContent('expected[0, 1]yours[1,0]')
  expect(screen.getByRole('button', { name: 'Publish' })).toBeDisabled()

  await userEvent.click(screen.getByRole('button', { name: 'Save' }))
  await screen.findByText('Saved')
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  await check()
  expect(await screen.findByText('Our solution passed every test in 0.21 seconds.')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Publish' })).toBeEnabled()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()

  // The check was for the saved version, and saving makes a new one
  await type('Title', 'Power duo')
  expect(screen.getByRole('button', { name: 'Check our solution' })).toBeDisabled()
  expect(screen.getByRole('button', { name: 'Publish' })).toBeDisabled()
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))
  expect(await screen.findByText('Before you can publish, our solution has to pass every test.')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Publish' })).toBeDisabled()
  expect(server.to('POST /admin/questions/5/verify')).toHaveLength(4)
})

test('a published question must be archived before it can change', async () => {
  const changed = { ...CONTENT, title: 'Power duo' }
  const server = fakeServer({
    'POST /auth/refresh': session(BOSS),
    'GET /admin/questions/5': question('PUBLISHED'),
    'POST /admin/questions/5/archive': question('ARCHIVED'),
    'PUT /admin/questions/5': question('ARCHIVED', changed),
    'POST /admin/questions/5/publish': [problem(409, 'Not now.'), question('PUBLISHED', changed)],
  })
  open('/admin/questions/5')

  expect(await screen.findByLabelText('Title')).toBeDisabled()
  expect(await screen.findByRole('textbox', { name: 'Our solution' })).toHaveAttribute('readonly')
  expect(screen.queryByRole('button', { name: 'Save' })).not.toBeInTheDocument()

  await userEvent.click(screen.getByRole('button', { name: 'Archive' }))
  expect(await screen.findByText('Archived. Players no longer see it.')).toBeInTheDocument()
  expect(screen.getByRole('textbox', { name: 'Our solution' })).not.toHaveAttribute('readonly')
  await type('Title', 'Power duo')
  expect(screen.getByRole('button', { name: 'Publish' })).toBeDisabled()
  await userEvent.click(screen.getByRole('button', { name: 'Save' }))
  expect(await screen.findByRole('heading', { name: 'Power duo' })).toBeInTheDocument()
  expect(server.to('PUT /admin/questions/5')[0].body).toEqual(changed)

  await userEvent.click(screen.getByRole('button', { name: 'Publish' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Not now.')
  await userEvent.click(screen.getByRole('button', { name: 'Publish' }))
  expect(await screen.findByText('Published. Players can see it now.')).toBeInTheDocument()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
  expect(screen.getByLabelText('Title')).toBeDisabled()
})
