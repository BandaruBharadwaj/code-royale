import { Client, ReconnectionTimeMode, TickerStrategy } from '@stomp/stompjs'

import { withClock } from './battles.js'
import { getAccessToken } from './client.js'

/** The server ends a connection together with the access token it was opened with. */
const SIGN_IN_AGAIN = 4001

const HEARTBEAT_MS = 10_000

/** Everybody who is listening at the moment, as { channel, onMessage, onConnection }. */
const listeners = new Set()

/** The whole tab shares one connection. It is open as long as somebody is listening. */
let connection = null

/**
 * Sends every battle of this player to `onBattle` whenever something changes in it. `onConnection`
 * gets true and false. Returns a function that stops listening.
 */
export function listenToBattles(onBattle, onConnection) {
  return listen('/user/queue/battles', (data) => onBattle(withClock({ data })), onConnection)
}

/** The same for the player's list of notifications. */
export function listenToNotifications(onNews, onConnection) {
  return listen('/user/queue/notifications', onNews, onConnection)
}

function listen(channel, onMessage, onConnection) {
  const listener = { channel, onMessage, onConnection }
  listeners.add(listener)
  if (connection) connection.join(listener)
  else connection = connect()
  return () => {
    listeners.delete(listener)
    connection.leave()
    if (listeners.size > 0) return
    connection.end()
    connection = null
  }
}

/** Opens a live connection. After a loss it connects again by itself. */
function connect() {
  const subscriptions = new Map()
  let isOpen = false
  let isEnded = false
  let renew = false

  const client = new Client({
    brokerURL: `${location.origin.replace(/^http/, 'ws')}/ws`,
    connectionTimeout: 5000,
    reconnectDelay: 1000,
    reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
    maxReconnectDelay: 15_000,
    // Both sides show that they are still there. The worker does it even while the tab is hidden.
    heartbeatIncoming: HEARTBEAT_MS,
    heartbeatOutgoing: HEARTBEAT_MS,
    heartbeatStrategy: TickerStrategy.Worker,
    async beforeConnect() {
      const token = await getAccessToken({ renew })
      renew = false
      client.connectHeaders = { Authorization: `Bearer ${token}` }
    },
    onConnect() {
      isOpen = true
      listeners.forEach(join)
    },
    onWebSocketClose({ code }) {
      renew = code === SIGN_IN_AGAIN
      isOpen = false
      subscriptions.clear()
      if (!isEnded) listeners.forEach((listener) => listener.onConnection(false))
    },
  })
  client.activate()

  function join({ channel, onConnection }) {
    if (!isOpen) return
    if (!subscriptions.has(channel)) {
      subscriptions.set(channel, client.subscribe(channel, ({ body }) => pass(channel, JSON.parse(body))))
    }
    onConnection(true)
  }

  return {
    join,
    /** Ends the channels that nobody needs any more. */
    leave() {
      const needed = new Set([...listeners].map(({ channel }) => channel))
      subscriptions.forEach((subscription, channel) => {
        if (needed.has(channel)) return
        subscription.unsubscribe()
        subscriptions.delete(channel)
      })
    },
    end() {
      isEnded = true
      // The polite way waits for an answer from the server, which may never come
      client.deactivate({ force: true })
    },
  }
}

function pass(channel, message) {
  listeners.forEach((listener) => {
    if (listener.channel === channel) listener.onMessage(message)
  })
}
