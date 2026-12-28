import { expect, test } from 'vitest'

import { findNewLines, readJava } from './javaCode.js'

/** For example "keyword:int" for every part that gets a colour. */
const coloured = (code) =>
  readJava(code).map((line) => line.filter(({ kind }) => kind).map(({ kind, text }) => `${kind}:${text}`))

const textOf = (code) =>
  readJava(code)
    .map((line) => line.map(({ text }) => text).join(''))
    .join('\n')

test('knows the parts of Java', () => {
  expect(coloured('int x = 0x1F + y1; // int')).toEqual([['keyword:int', 'number:0x1F', 'comment:// int']])
  expect(coloured('interface Printer { }')).toEqual([['keyword:interface']])
  expect(coloured(`char c = '"'; String s = "a\\"b // no";`)).toEqual([
    ['keyword:char', `string:'"'`, 'string:"a\\"b // no"'],
  ])
})

test('comments and text blocks go over several lines', () => {
  expect(coloured('/* one\n\ntwo */ int')).toEqual([['comment:/* one'], [], ['comment:two */', 'keyword:int']])
  expect(coloured('"""\n  "quoted"\n""" + 1')).toEqual([
    ['string:"""'],
    ['string:  "quoted"'],
    ['string:"""', 'number:1'],
  ])
})

test('never loses a letter, not even in broken code', () => {
  for (const code of ['', '\n\n', 'String s = "open\nint y;', "'", '/* open', '"""\nopen', '\tعدد größe 😀 #§ \\ `<b>`']) {
    expect(textOf(code)).toBe(code)
  }
})

const newLines = (before, after) => [...findNewLines(before.join('\n'), after.join('\n'))]

test('finds the lines that are new', () => {
  expect(newLines(['a', 'b', 'c'], ['a', 'b', 'c'])).toEqual([])
  expect(newLines(['a', 'c'], ['a', 'b', 'c'])).toEqual([1])
  expect(newLines(['a', 'b', 'c'], ['a', 'c'])).toEqual([])
  expect(newLines(['a', 'x', 'c', 'y', 'e'], ['a', 'b', 'c', 'd', 'e'])).toEqual([1, 3])
  expect(newLines(['a'], ['b', 'c'])).toEqual([0, 1])
  // The same line twice counts as new only once
  expect(newLines(['}'], ['}', '}'])).toHaveLength(1)
})

const lines = (name, count) => Array.from({ length: count }, (_, index) => name + index)

test('one changed line in very long code is found', () => {
  const before = lines('line', 5000)

  expect(newLines(before, before.with(2500, 'changed'))).toEqual([2500])
})

test('very different long codes are not compared line by line, so the page never stops', () => {
  const before = [...lines('a', 2000), 'same', ...lines('b', 2000)]
  const after = [...lines('c', 2000), 'same', ...lines('d', 2000)]

  // Comparing would find the same line in the middle, but takes 16 million steps
  expect(newLines(before, after)).toHaveLength(4001)
})
