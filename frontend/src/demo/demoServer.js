import { AxiosError } from 'axios'

import { push } from './DemoSocket.js'

/** Remembers in this tab what the visitor has done, so that reloading a page changes nothing. */
const MEMORY = 'code-royale:demo'

const START = { isIn: false, played: [], readUpTo: 0 }

const NOTHING_CHANGES = 'This demo is a recording, so nothing can be changed here.'
const NOT_RECORDED = 'This page is not part of the recording.'
const NO_SANDBOX = 'This demo is a recording without a server, so it cannot run your code.'
const NO_OPPONENTS =
  'This demo is a recording, so nobody is waiting here. Choose “Play the computer” to watch a battle.'

/** The clocks of the page and of the recording may differ by this much before the page gets a new time. */
const CLOCK_TOLERANCE_MS = 150

/**
 * Answers the requests of the website with what the real server has answered. `playback` plays the battle,
 * and `isStartPage` tells whether the visitor is on the start page, where nobody is signed in at first.
 */
export function createDemoServer({ recording, battle, playback, isStartPage }) {
  const { user, pages, pagesAfter } = recording
  const recordedId = recording.battle.id
  const recordedAt = Date.parse(recording.recordedAt)
  let memory = recall()

  /** Every battle needs its own id, or the website would take a second one for the first. */
  const [idStart, idEnd] = [recordedId.slice(0, -4), parseInt(recordedId.slice(-4), 16)]
  const idOf = (round) => idStart + (idEnd ^ round).toString(16).padStart(4, '0')
  const isOurs = (id) => id.slice(0, -4) === idStart
  const withId = (data, id) => JSON.parse(JSON.stringify(data).replaceAll(recordedId, id))
  const isOver = (id) => memory.played.includes(id) || (id === recordedId && memory.played.length > 0)

  function remember(changes) {
    memory = { ...memory, ...changes }
    try {
      sessionStorage.setItem(MEMORY, JSON.stringify(memory))
    } catch {
      // Then a reload starts from the beginning
    }
  }

  function battleAt({ id, time }) {
    return { ...withId(battle.stateAt(time), id), serverTime: new Date(recordedAt + time).toISOString() }
  }

  function start(id) {
    playback.start(id)
    return battleAt(playback.get())
  }

  function getBattle(id) {
    const now = playback.get()
    if (now.id === id) return battleAt(now)
    if (isOver(id)) return battleAt({ id, time: battle.end })
    // After a reload, or for somebody who was sent the address
    return isOurs(id) ? start(id) : null
  }

  function notifications() {
    const list = (memory.played.length > 0 && battle.newsAt(battle.end)) || pages['/notifications']
    const items = list.items.map((item) => ({ ...item, read: item.read || item.id <= memory.readUpTo }))
    return { ...list, items, unread: items.filter(({ read }) => !read).length, serverTime: new Date().toISOString() }
  }

  /** The routes that are more than a recorded page, as [status, body]. */
  function answer(method, path, body) {
    const [, id, action] = path.match(/^\/battles\/([0-9a-f-]{36})(?:\/([\w-]+))?$/) ?? []
    switch (`${method} ${id ? `/battles/{id}${action ? `/${action}` : ''}` : path}`) {
      case 'POST /auth/refresh':
        return memory.isIn || !isStartPage() ? signIn() : problem(401, 'Nobody is signed in.')
      case 'POST /auth/guest':
        return signIn()
      case 'POST /auth/logout':
        remember({ isIn: false })
        return [204, '']
      case 'POST /battles/computer':
      case 'POST /battles/{id}/rematch':
        return [201, playback.get().isRunning ? battleAt(playback.get()) : start(idOf(memory.played.length))]
      case 'GET /battles/current':
        return playback.get().isRunning ? [200, battleAt(playback.get())] : [204, '']
      case 'GET /battles/{id}': {
        const found = getBattle(id)
        return found ? [200, found] : problem(404, NOT_RECORDED)
      }
      case 'GET /battles/{id}/replay':
        return isOurs(id) ? [200, withId(recording.battle.replay, id)] : problem(404, NOT_RECORDED)
      case 'GET /notifications':
        return [200, notifications()]
      case 'POST /notifications/read':
        remember({ readUpTo: Math.max(memory.readUpTo, body.upTo ?? 0) })
        return [200, notifications()]
      case 'POST /battles/challenges':
      case 'POST /matchmaking/queue':
        return problem(409, NO_OPPONENTS)
      default:
        if (method === 'POST' && /\/(run|submissions)$/.test(path)) return problem(409, NO_SANDBOX)
        if (method !== 'GET') return problem(409, NOTHING_CHANGES)
        return getPage(path)
    }
  }

  function getPage(path) {
    const page = (memory.played.length > 0 && pagesAfter[path]) || pages[path]
    return page ? [200, page] : problem(404, NOT_RECORDED)
  }

  function signIn() {
    remember({ isIn: true })
    return [200, { accessToken: 'demo', expiresInSeconds: 900, user }]
  }

  // While the battle runs, the page hears about every change, as from the real server
  let shown = { id: null, state: null, ahead: 0 }
  playback.listen(() => {
    const now = playback.get()
    if (!now.isRunning && !isOver(now.id)) {
      remember({ played: [...memory.played, now.id] })
      push('/user/queue/notifications', notifications())
    }
    const state = battle.stateAt(now.time)
    const ahead = recordedAt + now.time - Date.now()
    const isClockRight = shown.id === now.id && Math.abs(ahead - shown.ahead) <= CLOCK_TOLERANCE_MS
    if (isClockRight && shown.state === state) return
    shown = { id: now.id, state, ahead }
    push('/user/queue/battles', battleAt(now))
  })

  /** Takes the place of the network, below axios. */
  return async function adapter(config) {
    config.signal?.throwIfAborted?.()
    const params = new URLSearchParams(Object.entries(config.params ?? {}).filter(([, value]) => value !== undefined))
    const path = params.size > 0 ? `${config.url}?${params}` : config.url
    const [status, data] = answer(config.method.toUpperCase(), path, config.data ? JSON.parse(config.data) : {})
    const response = { status, data, headers: {}, config }
    if (status >= 400) throw new AxiosError(`Status ${status}`, null, config, null, response)
    // The website may change what it gets, but the recording has to stay as it is
    return { ...response, data: structuredClone(data) }
  }
}

const problem = (status, detail) => [status, { status, detail }]

function recall() {
  try {
    return { ...START, ...JSON.parse(sessionStorage.getItem(MEMORY)) }
  } catch {
    return START
  }
}
