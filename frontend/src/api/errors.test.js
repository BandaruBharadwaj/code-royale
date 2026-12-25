import { expect, test } from 'vitest'

import { describeError } from './errors.js'

const answer = (status, data) => ({ response: { status, data } })

test.each([
  ['a known problem', answer(429, { detail: 'Too many attempts.' }), 'Too many attempts.'],
  ['a server error, whose details stay hidden', answer(500, { detail: 'secret' }), 'Something went wrong on our side. Please try again.'],
  ['a sandbox that is not available', answer(503, { detail: 'Not your fault.' }), 'Not your fault.'],
  ['an answer that is not ours', answer(400, '<html></html>'), 'Something went wrong on our side. Please try again.'],
  ['a proxy without a backend', answer(502, ''), 'The server cannot be reached. Please try again in a moment.'],
  ['no connection', new Error('Network Error'), 'The server cannot be reached. Please try again in a moment.'],
])('describes %s', (_case, error, message) => {
  expect(describeError(error)).toEqual({ fields: {}, message })
})

test('keeps errors at their fields', () => {
  expect(describeError(answer(400, { detail: 'Check', errors: { email: 'Wrong' } }))).toEqual({
    fields: { email: 'Wrong' },
    message: null,
  })
})
