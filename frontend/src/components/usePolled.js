import { useCallback, useEffect, useState } from 'react'

import { describeError } from '../api/errors.js'

const NOTHING = { data: null, error: null, problem: null }

function isOlder(answer, other) {
  // Battles are numbered, so the clock decides only between two answers with the same number
  if (answer.revision !== other.revision) return answer.revision < other.revision
  return Date.parse(answer.serverTime) < Date.parse(other.serverTime)
}

/**
 * Asks the server again and again. Returns
 * - data: the newest answer
 * - error: why it stopped asking, for example because there is no such battle
 * - problem: why the last question had no answer. It keeps asking.
 * - update: shows an answer that came another way, for example from a click
 * - askNow: does not wait until it is time to ask again
 *
 * `load` gets an abort signal. Wrap it in useCallback if it depends on something. `isLast` tells
 * whether an answer can still change. Declare it outside of the component.
 */
export function usePolled(load, everyMs, isLast) {
  const [answer, setAnswer] = useState(NOTHING)
  // Every new number starts with a question
  const [round, setRound] = useState(0)
  const askNow = useCallback(() => setRound((now) => now + 1), [])

  const update = useCallback((data) => {
    setAnswer((now) => {
      // An answer that was on its way during a click must not undo what the click changed
      return now.data && isOlder(data, now.data) ? { ...now, problem: null } : { ...NOTHING, data }
    })
  }, [])

  useEffect(() => {
    const abort = new AbortController()
    let timer
    async function ask() {
      try {
        const data = await load(abort.signal)
        if (abort.signal.aborted) return
        update(data)
        if (isLast?.(data)) return
      } catch (reason) {
        if (abort.signal.aborted) return
        const { message } = describeError(reason)
        if ([400, 403, 404].includes(reason.response?.status)) {
          setAnswer({ ...NOTHING, error: message })
          return
        }
        setAnswer((now) => ({ ...now, problem: message }))
      }
      timer = setTimeout(ask, everyMs)
    }
    ask()
    return () => {
      abort.abort()
      clearTimeout(timer)
    }
  }, [load, everyMs, isLast, update, round])

  return { ...answer, update, askNow }
}
