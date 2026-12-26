import { useEffect, useRef, useState } from 'react'

import { describeError } from '../api/errors.js'
import { runCode, submitCode } from '../api/practice.js'

const SEND = { run: runCode, submit: submitCode }

/**
 * Runs or submits code. `attempt` is null at first and then { kind, code } together with
 * isWaiting, result or error. `onSolved` is called when submitted code has passed all tests.
 */
export function useAttempt(slug, onSolved) {
  const [attempt, setAttempt] = useState(null)
  const abort = useRef(null)

  useEffect(() => () => abort.current?.abort(), [])

  async function start(kind, code) {
    if (attempt?.isWaiting) return
    abort.current = new AbortController()
    const { signal } = abort.current
    setAttempt({ kind, code, isWaiting: true })
    try {
      const result = await SEND[kind](slug, code, signal)
      setAttempt({ kind, code, result })
      if (kind === 'submit' && result.status === 'ACCEPTED') onSolved()
    } catch (error) {
      if (signal.aborted) return
      const { message, fields } = describeError(error)
      setAttempt({ kind, code, error: message ?? Object.values(fields)[0] })
    }
  }

  return { attempt, start }
}
