const CONNECTING = 0
const OPEN = 1
const CLOSED = 3

const sockets = new Set()

/**
 * Takes the place of the browser's WebSocket and speaks as much STOMP as the website needs. So the
 * website's own code for the live connection runs in the demo too.
 */
export class DemoSocket {
  readyState = CONNECTING
  /** The ids that the website has given to its channels. */
  channels = new Map()

  constructor() {
    sockets.add(this)
    setTimeout(() => {
      if (this.readyState !== CONNECTING) return
      this.readyState = OPEN
      this.onopen?.()
    })
  }

  send(frame) {
    const [command, ...lines] = frame.split('\n')
    const read = (name) => lines.find((line) => line.startsWith(`${name}:`))?.slice(name.length + 1)
    if (command === 'CONNECT') this.receive('CONNECTED\nversion:1.2\nheart-beat:0,0\n\n')
    if (command === 'SUBSCRIBE') this.channels.set(read('destination'), read('id'))
    if (command === 'UNSUBSCRIBE') {
      this.channels.forEach((id, channel) => {
        if (id === read('id')) this.channels.delete(channel)
      })
    }
  }

  close() {
    if (this.readyState === CLOSED) return
    this.readyState = CLOSED
    sockets.delete(this)
    this.onclose?.({ code: 1000, reason: '', wasClean: true })
  }

  receive(frame) {
    this.onmessage?.({ data: `${frame}\0` })
  }
}

/** Sends something new to everybody who listens to this channel. */
export function push(channel, message) {
  sockets.forEach((socket) => {
    const id = socket.channels.get(channel)
    if (id === undefined) return
    const headers = ['MESSAGE', `subscription:${id}`, 'message-id:1', `destination:${channel}`]
    socket.receive([...headers, '', JSON.stringify(message)].join('\n'))
  })
}
