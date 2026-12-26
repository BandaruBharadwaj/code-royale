import { Client, ReconnectionTimeMode, TickerStrategy } from '@stomp/stompjs'

import { withClock } from './battles.js'
import { getAccessToken } from './client.js'

/** The server ends a connection together with the access token it was opened with. */
const SIGN_IN_AGAIN = 4001

const HEARTBEAT_MS = 10_000

/**
 * Opens a live connection. The server sends the whole battle whenever something changes in it.
 * After a loss it connects again by itself. `onConnection` gets true and false. Returns a function
 * that ends all of that.
 */
export function listenToBattles(onBattle, onConnection) {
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
      client.subscribe('/user/queue/battles', ({ body }) => onBattle(withClock({ data: JSON.parse(body) })))
      onConnection(true)
    },
    onWebSocketClose({ code }) {
      renew = code === SIGN_IN_AGAIN
      onConnection(false)
    },
  })
  client.activate()
  // The polite way waits for an answer from the server, which may never come
  return () => client.deactivate({ force: true })
}
