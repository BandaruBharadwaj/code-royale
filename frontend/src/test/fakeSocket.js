import { act, waitFor } from '@testing-library/react'

const CONNECTING = 0
const OPEN = 1
const CLOSED = 3

export const BATTLES = '/user/queue/battles'
export const NOTIFICATIONS = '/user/queue/notifications'

/**
 * Takes the place of the browser's live connection and speaks as much STOMP as our website needs.
 * Nothing connects by itself, so tests without live news do not notice it.
 */
export class FakeSocket {
  static all = []

  readyState = CONNECTING
  token = null
  /** The ids that the website has given to its channels. */
  channels = new Map()

  constructor(url) {
    this.url = url
    FakeSocket.all.push(this)
  }

  /** Called by the website. */
  send(frame) {
    const [command, ...lines] = frame.split('\n')
    const headers = Object.fromEntries(lines.map((line) => [line.split(':')[0], line.slice(line.indexOf(':') + 1)]))
    if (command === 'CONNECT') {
      this.token = headers.Authorization
      this.receive('CONNECTED\nversion:1.2\nheart-beat:0,0\n\n')
    }
    if (command === 'SUBSCRIBE') this.channels.set(headers.destination, headers.id)
    if (command === 'UNSUBSCRIBE') {
      this.channels.forEach((id, channel) => {
        if (id === headers.id) this.channels.delete(channel)
      })
    }
  }

  /** Called by the website. */
  close() {
    this.end(1000)
  }

  receive(frame) {
    this.onmessage({ data: `${frame}\0` })
  }

  end(code) {
    if (this.readyState === CLOSED) return
    this.readyState = CLOSED
    this.onclose?.({ code, reason: '', wasClean: code === 1000 })
  }

  // ---- For tests

  /** The server sends something new, normally a battle. */
  async push(message, channel = BATTLES) {
    if (!this.channels.has(channel)) throw new Error(`The website is not listening to ${channel}`)
    await act(async () =>
      this.receive(
        [
          'MESSAGE',
          `subscription:${this.channels.get(channel)}`,
          'message-id:1',
          `destination:${channel}`,
          '',
          JSON.stringify(message),
        ].join('\n'),
      ),
    )
  }

  /** The connection is lost, or the server closes it with a reason. */
  async drop(code = 1006) {
    await act(async () => this.end(code))
  }
}

/** Lets the website's newest connection succeed, and waits until it is listening. */
export async function connectLive() {
  const waiting = () => FakeSocket.all.find((socket) => socket.readyState === CONNECTING)
  await waitFor(() => {
    if (!waiting()) throw new Error('The website has not opened a connection')
  })
  const socket = waiting()
  await act(async () => {
    socket.readyState = OPEN
    socket.onopen()
  })
  await waitFor(() => {
    if (socket.channels.size === 0) throw new Error('The website is not listening')
  })
  return socket
}

export const openSockets = () => FakeSocket.all.filter((socket) => socket.readyState !== CLOSED)

/** Whether the website wants to hear about battles at the moment. */
export const listensToBattles = () => openSockets().some((socket) => socket.channels.has(BATTLES))
