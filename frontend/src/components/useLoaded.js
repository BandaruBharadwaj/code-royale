import { useEffect, useState } from 'react'

import { describeError } from '../api/errors.js'

/**
 * Loads what a page shows. Returns { data } or { error }, and {} while waiting.
 * `load` gets an abort signal. Wrap it in useCallback if it depends on something.
 */
export function useLoaded(load) {
  const [answer, setAnswer] = useState({ to: null, result: {} })

  useEffect(() => {
    const abort = new AbortController()
    const show = (result) => {
      if (!abort.signal.aborted) setAnswer({ to: load, result })
    }
    load(abort.signal).then(
      (data) => show({ data }),
      (error) => show({ error: describeError(error).message }),
    )
    return () => abort.abort()
  }, [load])

  // The answer to an earlier question must not appear on this page
  return answer.to === load ? answer.result : {}
}
