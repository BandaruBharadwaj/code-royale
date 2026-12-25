import { act, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, expect, test, vi } from 'vitest'

import { battleAt, FINAL_SCORE } from './exampleBattle.js'
import { formatClock } from './time.js'
import ExampleBattle from './ExampleBattle.jsx'

afterEach(() => vi.useRealTimers())

test('starts with a full clock and no tests passed', () => {
  expect(battleAt(0)).toMatchObject({ secondsLeft: 1200, asha: 0, ben: 0, finished: false })
})

test('shows the latest result of each player', () => {
  expect(battleAt(400)).toMatchObject({ asha: 6, ben: 8, finished: false })
})

test('stops at the winning submission', () => {
  expect(battleAt(9999)).toMatchObject({ secondsLeft: 720, asha: 10, ben: 8, finished: true })
})

test('the example scores follow the scoring rules', () => {
  const timeBonus = Math.floor((120 * 720) / 1200)
  const ashaScore = 160 + 640 + (timeBonus - 10) + 80
  const benScore = 160 + Math.floor((640 * 5) / 7)
  const benCouldStillReach = 800 + 80 + (timeBonus - 20)

  expect(FINAL_SCORE).toEqual({ asha: ashaScore, ben: benScore })
  expect(benCouldStillReach).toBeLessThan(ashaScore)
})

test.each([
  [1200, '20:00'],
  [61, '01:01'],
  [59.2, '01:00'],
  [0, '00:00'],
])('formats %s seconds as %s', (seconds, text) => {
  expect(formatClock(seconds)).toBe(text)
})

test('plays to the end and can be replayed', () => {
  vi.useFakeTimers()
  render(<ExampleBattle />)
  expect(screen.getByText('20:00')).toBeInTheDocument()

  act(() => vi.advanceTimersByTime(15_000))
  expect(screen.getByText('Asha wins')).toBeInTheDocument()

  fireEvent.click(screen.getByRole('button', { name: 'Replay' }))
  expect(screen.getByText('20:00')).toBeInTheDocument()
  expect(screen.queryByText('Asha wins')).not.toBeInTheDocument()
})
