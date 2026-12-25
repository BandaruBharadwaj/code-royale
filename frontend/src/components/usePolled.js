import { useCallback, useEffect, useState } from 'react'

import { describeError } from '../api/errors.js'

const NOTHING = { data: null, error: null, problem: null }

/**
 * Asks the server again and again. Returns
 * - data: the newest answer
 * - error: why it stopped asking, for example because there is no such battle
 * - problem: why the last question had no answer. It keeps asking.
 * - update: shows an answer that came another way, for example from a click
 *
 * `load` gets an abort signal. Wrap it in useCallback if it depends on something. `isLast` tells
 * whether an answer can still change. Declare it outside of the component.
 */
export function usePolled(load, everyMs, isLast) {
  const [answer, setAnswer] = useState(NOTHING)

  const update = useCallback((data) => {
    setAnswer((now) => {
      // An answer that was on its way during a click must not undo what the click changed
      const isOld = now.data && Date.parse(data.serverTime) < Date.parse(now.data.serverTime)
      return isOld ? { ...now, problem: null } : { ...NOTHING, data }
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
  }, [load, everyMs, isLast, update])

  return { ...answer, update }
}
