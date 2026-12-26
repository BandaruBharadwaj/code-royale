import { act, waitFor } from '@testing-library/react'

const CONNECTING = 0
const OPEN = 1
const CLOSED = 3

/**
 * Takes the place of the browser's live connection and speaks as much STOMP as our website needs.
 * Nothing connects by itself, so tests without live news do not notice it.
 */
export class FakeSocket {
  static all = []

  readyState = CONNECTING
  token = null
  channel = null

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
    if (command === 'SUBSCRIBE') {
      this.channel = headers.destination
      this.subscription = headers.id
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

  /** The server sends a new state of the battle. */
  async push(battle) {
    await act(async () =>
      this.receive(
        [
          'MESSAGE',
          `subscription:${this.subscription}`,
          'message-id:1',
          `destination:${this.channel}`,
          '',
          JSON.stringify(battle),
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
    if (!socket.channel) throw new Error('The website is not listening')
  })
  return socket
}

export const openSockets = () => FakeSocket.all.filter((socket) => socket.readyState !== CLOSED)
