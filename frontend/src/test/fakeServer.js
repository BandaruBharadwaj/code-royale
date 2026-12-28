import { AxiosError } from 'axios'

import { api, publicApi, setAccess } from '../api/client.js'

export const ASHA = {
  username: 'Asha',
  email: 'asha@example.com',
  displayName: 'Asha R.',
  avatarKey: 'gem',
  bio: 'Hello\nthere',
  guest: false,
  roles: ['PLAYER'],
  memberSince: '2026-12-01T10:00:00Z',
}

export const BOSS = { ...ASHA, username: 'Boss', displayName: 'Boss', roles: ['ADMIN', 'PLAYER'] }

/** Somebody without email and password. */
export const GUEST = {
  ...ASHA,
  username: 'Guest-k3v9qx',
  email: null,
  displayName: 'Guest k3v9qx',
  bio: null,
  guest: true,
}

export const session = (user = ASHA, accessToken = 'token-1') => [200, { accessToken, expiresInSeconds: 900, user }]

export const problem = (status, detail, errors) => [status, { status, detail, errors }]

export const NO_ANSWER = [0]

/** The numbers of a player who has just started. `changes` go into the innermost object they fit in. */
export const progressOf = ({ coins = 0, streak, ...progress } = {}) => ({
  progress: {
    xp: 0,
    level: 1,
    levelStartsAt: 0,
    nextLevelAt: 100,
    rank: 'ROOKIE_CODER',
    nextRank: 'APPRENTICE',
    nextRankAt: 1000,
    ...progress,
  },
  coins,
  streak: { days: 0, best: 0, countedToday: false, dayEndsAt: '2026-12-27T00:00:00Z', ...streak },
})

/** Every page for players asks for this, so tests only name it if it matters. */
const EVERYWHERE = {
  'GET /battles': [200, []],
  'GET /users/me/progress': [200, progressOf()],
  'GET /notifications': [200, { unread: 0, items: [], serverTime: '2026-12-26T10:00:00Z' }],
}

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
      params: config.params ?? null,
      body: config.data ? JSON.parse(config.data) : null,
    }
    config.signal?.throwIfAborted()
    requests.push(request)
    let answer = routes[name] ?? EVERYWHERE[name]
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
