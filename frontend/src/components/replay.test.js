import { expect, test } from 'vitest'

import { countCodes, drawPoints, findMoments, readReplay } from './replay.js'

const at = (second) => new Date(Date.parse('2026-12-28T10:00:00Z') + second * 1000).toISOString()
const code = (second, points, sourceCode = 'x') => ({ receivedAt: at(second), points, sourceCode })
const replay = (changes) => ({
  startsAt: at(0),
  endedAt: at(200),
  you: { username: 'Asha', codes: [code(50, 320, 'one'), code(100, 950, 'two')] },
  opponent: { username: 'Ben', codes: [code(50, 0)] },
  ...changes,
})

test('every code knows its moment and what was there before', () => {
  const { seconds, you, opponent } = readReplay(replay())

  expect(seconds).toBe(200)
  expect(you.codes.map(({ second, before }) => [second, before])).toEqual([
    [50, null],
    [100, 'one'],
  ])
  expect([0, 49, 50, 99, 100, 200].map((second) => countCodes(you, second))).toEqual([0, 0, 1, 1, 2, 2])
  expect(countCodes(opponent, 200)).toBe(1)
})

test('steps go from code to code, and codes at the same time are one step', () => {
  expect(findMoments(readReplay(replay()))).toEqual([0, 50, 100, 200])
})

test('draws the points as steps', () => {
  const { seconds, you, opponent } = readReplay(replay())

  expect(drawPoints(you, seconds)).toBe('M 0 100 H 25 V 68 H 50 V 5 H 100')
  expect(drawPoints(opponent, seconds)).toBe('M 0 100 H 25 V 100 H 100')
  expect(drawPoints({ codes: [] }, seconds)).toBe('M 0 100  H 100')
})

test('a battle can end at once or with its last code', () => {
  const nobody = { codes: [] }

  expect(readReplay(replay({ endedAt: at(0), you: nobody, opponent: nobody })).seconds).toBe(1)
  expect(readReplay(replay({ endedAt: at(99) })).seconds).toBe(100)
})
