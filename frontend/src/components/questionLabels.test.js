import { readFileSync } from 'node:fs'

import { expect, test } from 'vitest'

import { DIFFICULTIES, STATUSES, TOPICS, VALUE_TYPES } from './questionLabels.js'

const java = (name) => readFileSync(`../backend/src/main/java/com/coderoyale/question/domain/${name}.java`, 'utf8')
const names = (name) => java(name).split('{')[1].match(/[A-Z_]+/g)

test('website and backend know the same values', () => {
  expect(Object.keys(DIFFICULTIES)).toEqual(names('Difficulty'))
  expect(Object.keys(STATUSES)).toEqual(names('QuestionStatus'))
  expect(Object.keys(TOPICS)).toEqual(names('Topic'))
  expect(VALUE_TYPES).toEqual([...java('ValueType').matchAll(/^\t[A-Z_]+\("([^"]+)"/gm)].map((match) => match[1]))
})
