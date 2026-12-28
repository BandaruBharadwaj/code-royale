import { useState } from 'react'

import { describeError } from '../api/errors.js'
import { useSession } from '../session/session.js'

/** The way in without email and password. Afterwards the gate leads on, as after signing in. */
export default function GuestEntry() {
  const { playAsGuest } = useSession()
  const [isSending, setIsSending] = useState(false)
  const [error, setError] = useState(null)

  async function enter() {
    if (isSending) return
    setIsSending(true)
    setError(null)
    try {
      await playAsGuest()
    } catch (reason) {
      setError(describeError(reason).message)
      setIsSending(false)
    }
  }

  return (
    <div className="sign-in__guest">
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <button className="button button--quiet" type="button" aria-disabled={isSending} onClick={enter}>
        {isSending ? 'One moment…' : 'Play as a guest'}
      </button>
      <p>No email, no password. You can turn it into a real account later.</p>
    </div>
  )
}
