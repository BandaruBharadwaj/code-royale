import { useEffect, useState } from 'react'

import { describeError } from '../api/errors.js'
import { getPlayer } from '../api/players.js'

/** What everybody may know about a player, as { player, error }. Both are null while it loads. */
export function usePlayer(username) {
  const [loaded, setLoaded] = useState({ player: null, error: null })

  useEffect(() => {
    const abort = new AbortController()
    getPlayer(username, abort.signal).then(
      (player) => setLoaded({ player, error: null }),
      (error) => {
        if (!abort.signal.aborted) setLoaded({ player: null, error: describeError(error).message })
      },
    )
    return () => abort.abort()
  }, [username])

  return loaded
}
