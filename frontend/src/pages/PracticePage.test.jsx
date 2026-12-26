import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test } from 'vitest'

import { fakeServer, NO_ANSWER, session } from '../test/fakeServer.js'
import { currentPath, open } from '../test/open.jsx'

const QUESTIONS = [
  { slug: 'mirror-tag', title: 'Mirror tag', difficulty: 'EASY', topic: 'STRINGS' },
  { slug: 'power-pair', title: 'Power pair', difficulty: 'EASY', topic: 'HASH_MAPS' },
  { slug: 'castle-rain', title: 'Rain on the castle', difficulty: 'HARD', topic: 'ARRAYS' },
]

const titles = () => screen.queryAllByRole('listitem').map((item) => item.querySelector('strong').textContent)

test('questions can be filtered by difficulty and topic', async () => {
  fakeServer({ 'POST /auth/refresh': session(), 'GET /questions': [200, QUESTIONS] })
  open('/arena')
  await userEvent.click(await screen.findByRole('link', { name: 'Practice' }))
  expect(screen.queryByRole('link', { name: 'Admin' })).not.toBeInTheDocument()

  expect(await screen.findByRole('heading', { name: 'Practice arena' })).toBeInTheDocument()
  expect(titles()).toEqual(['Mirror tag', 'Power pair', 'Rain on the castle'])
  expect(screen.getByRole('link', { name: /Mirror tag.*Easy.*Strings/ })).toHaveAttribute('href', '/practice/mirror-tag')
  // Only topics that have a question
  expect([...screen.getByLabelText('Topic').options].map((option) => option.text)).toEqual([
    'All',
    'Arrays',
    'Strings',
    'Hash maps',
  ])

  await userEvent.selectOptions(screen.getByLabelText('Difficulty'), 'Easy')
  expect(titles()).toEqual(['Mirror tag', 'Power pair'])
  await userEvent.selectOptions(screen.getByLabelText('Topic'), 'Strings')
  expect(titles()).toEqual(['Mirror tag'])
  expect(screen.getByRole('status')).toHaveTextContent('1 question')

  await userEvent.selectOptions(screen.getByLabelText('Difficulty'), 'Hard')
  expect(titles()).toEqual([])
  await userEvent.click(screen.getByRole('button', { name: 'Show all' }))
  expect(titles()).toHaveLength(3)
})

test('questions that you have solved are marked', async () => {
  fakeServer({
    'POST /auth/refresh': session(),
    'GET /questions': [200, QUESTIONS],
    'GET /practice/solved': [200, ['power-pair', 'an-archived-question']],
  })
  open('/practice')

  expect(await screen.findByText('✓ Solved')).toBeInTheDocument()
  expect(screen.getByRole('link', { name: /Power pair.*Solved/ })).toBeInTheDocument()
  expect(titles()).toHaveLength(3)
})

test('the address remembers the filter', async () => {
  fakeServer({ 'POST /auth/refresh': session(), 'GET /questions': [200, QUESTIONS] })
  open('/practice?difficulty=HARD')

  expect(await screen.findByLabelText('Difficulty')).toHaveValue('HARD')
  expect(titles()).toEqual(['Rain on the castle'])
  expect(currentPath()).toBe('/practice')
})

test('a silent server is explained', async () => {
  fakeServer({ 'POST /auth/refresh': session(), 'GET /questions': NO_ANSWER })
  open('/practice')

  expect(await screen.findByRole('alert')).toHaveTextContent('The server cannot be reached')
})
