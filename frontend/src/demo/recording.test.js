import { describe, expect, it } from 'vitest'

import { countTests } from '../components/battleEnd.js'
import { readBattle } from './recordedBattle.js'
import recording from './recording.json'
import { applyChange, findChange } from './textChange.js'

const { battle, pages, pagesAfter } = recording
const { states, typing, replay } = battle
const read = readBattle(battle)

describe('a change between two texts', () => {
  it.each([
    ['', 'new'],
    ['old', ''],
    ['same', 'same'],
    ['aa', 'aaa'],
    ['empty = fresh;', 'empty = empty % exchange + fresh;'],
    ['one\ntwo', 'one\nand\ntwo'],
  ])('turns %j into %j', (from, to) => {
    expect(applyChange(from, findChange(from, to))).toBe(to)
  })

  it('is as small as possible', () => {
    expect(findChange('int a = 1;', 'int a = 25;')).toEqual({ offset: 8, remove: 1, insert: '25' })
    expect(findChange('same', 'same')).toEqual({ offset: 4, remove: 0, insert: '' })
  })
})

describe('the recording', () => {
  it('shows a battle from the countdown to the victory', () => {
    expect(states[0]).toMatchObject({ at: 0, battle: { status: 'COUNTDOWN', question: null } })
    expect(states.at(-1).battle).toMatchObject({ status: 'COMPLETED', result: { outcome: 'WIN' } })
    const times = states.map(({ at }) => at)
    expect(times).toEqual(times.toSorted((one, other) => one - other))
  })

  it('has a first program that passes the public tests, but not all of them', () => {
    const [first, second] = states.at(-1).battle.you.attempts
    const { question } = states.at(-1).battle
    expect(first.testsPassed).toBeGreaterThanOrEqual(question.examples.length)
    expect(first.testsPassed).toBeLessThan(countTests(question))
    expect(second.testsPassed).toBe(countTests(question))
  })

  it('types exactly the programs that were judged, and finishes before they are sent', () => {
    expect(replay.you.codes).toHaveLength(typing.length)
    replay.you.codes.forEach(({ sourceCode, receivedAt }, index) => {
      const sentAt = Date.parse(receivedAt) - Date.parse(recording.recordedAt)
      expect(typing[index].to).toBeLessThan(sentAt)
      expect(read.editorAt(sentAt).code).toBe(sourceCode)
    })
  })

  it('keeps secrets', () => {
    const text = JSON.stringify(recording)
    expect(text).not.toMatch(/accessToken|refreshToken|password|@example|referenceSolution|eyJ/i)
    const tests = states.flatMap(({ battle: { work } }) => work?.lastSubmission?.tests ?? [])
    const hidden = tests.filter((test) => test.hidden)
    expect(hidden.length).toBeGreaterThan(0)
    hidden.forEach((test) => expect(Object.keys(test).toSorted()).toEqual(['hidden', 'passed']))
  })

  it('has every page that the others link to', () => {
    const players = Object.entries(pages)
      .filter(([path]) => path.startsWith('/leaderboards'))
      .flatMap(([path, { players: before }]) => [...before, ...(pagesAfter[path]?.players ?? [])])
    expect(players.length).toBeGreaterThan(20)
    players.forEach(({ username }) => {
      expect(pages).toHaveProperty([`/players/${username}`])
      expect(pages).toHaveProperty([`/players/${username}/achievements`])
    })
    pages['/questions'].forEach(({ slug }) => expect(pages).toHaveProperty([`/questions/${slug}`]))
  })
})

describe('the speed', () => {
  it('is normal whenever something happens', () => {
    states.forEach(({ at }) => {
      expect(read.speedAt(at)).toBe(1)
      expect(read.speedAt(at + 2000)).toBe(1)
    })
  })

  it('brings visitors to the result in less than a minute', () => {
    let seconds = 0
    for (let time = 0; time < read.end; seconds += 0.1) time += 100 * read.speedAt(time)
    expect(seconds).toBeGreaterThan(20)
    expect(seconds).toBeLessThan(60)
  })
})

describe('the typing', () => {
  it('goes from left to right and never shows a half-finished indentation', () => {
    const [{ from, to }] = typing
    const { starterCode } = states.find(({ battle: { question } }) => question).battle.question
    expect(read.editorAt(from - 1)).toEqual({ code: starterCode, caret: null })
    const steps = Array.from({ length: 100 }, (_, step) => read.editorAt(from + ((to - from) * step) / 100))
    const { code: finished } = read.editorAt(to)
    steps.forEach(({ code, caret }, index) => {
      // The caret stands behind what was typed, and the brackets below it have been there from the beginning
      expect(finished.startsWith(code.slice(0, caret))).toBe(true)
      expect(code.slice(caret)).toBe('\n    }\n}\n')
      expect(code.slice(0, caret)).not.toMatch(/\n {0,7}$/)
      if (index > 0) expect(caret).toBeGreaterThanOrEqual(steps[index - 1].caret)
    })
  })

  it('corrects the mistake in the middle of its line', () => {
    const [, { from, to }] = typing
    const lineAt = (time) => {
      const { code, caret } = read.editorAt(time)
      return code.slice(code.lastIndexOf('\n', caret - 1) + 1, code.indexOf('\n', caret)).trim()
    }
    expect(lineAt(from)).toBe('empty = fresh;')
    expect(lineAt(to)).toBe('empty = empty % exchange + fresh;')
  })

  it('opens the part of the page where something happens', () => {
    const [first, second] = typing
    const verdictAt = states.find(({ battle: { you } }) => you.attempts?.[0]?.checked).at
    expect(read.viewAt(first.from - 1)).toBe('question')
    expect(read.viewAt(first.to)).toBe('code')
    expect(read.viewAt(verdictAt)).toBe('tests')
    expect(read.viewAt(second.from)).toBe('code')
    expect(read.viewAt(read.end)).toBe('tests')
  })
})
