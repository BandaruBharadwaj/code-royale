import { AxiosError } from 'axios'

import { api, publicApi, setAccess } from '../api/client.js'

export const ASHA = {
  username: 'Asha',
  email: 'asha@example.com',
  displayName: 'Asha R.',
  avatarKey: 'gem',
  bio: 'Hello\nthere',
  roles: ['PLAYER'],
  memberSince: '2026-12-01T10:00:00Z',
}

export const BOSS = { ...ASHA, username: 'Boss', displayName: 'Boss', roles: ['ADMIN', 'PLAYER'] }

export const session = (user = ASHA, accessToken = 'token-1') => [200, { accessToken, expiresInSeconds: 900, user }]

export const problem = (status, detail, errors) => [status, { status, detail, errors }]

export const NO_ANSWER = [0]

/**
 * Answers requests in place of the backend, below axios, so that our own client code is
 * tested too. Every route is "METHOD /path" with an answer [status, body], a list of
 * answers for one request after the other, or a function.
 */
export function fakeServer(routes) {
  const requests = []

  async function adapter(config) {
    const name = `${config.method.toUpperCase()} ${config.url}`
    const request = {
      name,
      token: config.headers.get('Authorization') ?? null,
      idempotencyKey: config.headers.get('Idempotency-Key') ?? null,
      body: config.data ? JSON.parse(config.data) : null,
    }
    config.signal?.throwIfAborted()
    requests.push(request)
    let answer = routes[name]
    const isList = Array.isArray(answer) && typeof answer[0] !== 'number'
    if (isList) answer = answer.length > 1 ? answer.shift() : answer[0]
    if (typeof answer === 'function') answer = await answer(request)
    if (!answer) throw new Error(`The test has no answer for ${name}`)

    const [status, data] = answer
    if (status === 0) throw new AxiosError('Network Error', AxiosError.ERR_NETWORK, config)
    const response = { status, data, headers: {}, config }
    if (status >= 400) throw new AxiosError(`Status ${status}`, null, config, null, response)
    return response
  }

  setAccess(null, null)
  api.defaults.adapter = adapter
  publicApi.defaults.adapter = adapter
  return {
    requests,
    to: (name) => requests.filter((request) => request.name === name),
  }
}
