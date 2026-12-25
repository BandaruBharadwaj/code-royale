import { useEffect, useState } from 'react'

import { isServerUp } from '../api/status.js'
import './ServerStatus.css'

const CHECK_EVERY_MS = 30_000

const LABELS = {
  checking: 'Checking server',
  online: 'Server online',
  offline: 'Server offline',
}

export default function ServerStatus() {
  const [state, setState] = useState('checking')

  useEffect(() => {
    const abort = new AbortController()

    async function check() {
      const up = await isServerUp(abort.signal)
      if (!abort.signal.aborted) setState(up ? 'online' : 'offline')
    }

    check()
    const timer = setInterval(check, CHECK_EVERY_MS)
    return () => {
      abort.abort()
      clearInterval(timer)
    }
  }, [])

  return (
    <p className={`server-status server-status--${state}`} role="status">
      <span className="server-status__dot" aria-hidden="true" />
      {LABELS[state]}
    </p>
  )
}
