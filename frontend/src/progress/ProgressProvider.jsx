import { useCallback, useEffect, useMemo, useReducer, useRef, useState } from 'react'

import { listenToNotifications } from '../api/live.js'
import { getNotifications, getProgress, readNotifications } from '../api/progress.js'
import { ProgressContext } from './progress.js'

const START = { news: null, newest: null, newRank: null }

/** Keeps XP, coins and notifications up to date for all pages. */
export default function ProgressProvider({ children }) {
  const [progress, setProgress] = useState(null)
  const [{ news, newest, newRank }, dispatch] = useReducer(reduce, START)
  const abort = useRef(null)

  /** Without an answer, the player keeps seeing what was known before. The next change asks again. */
  const refresh = useCallback(() => {
    // Only the newest question counts
    abort.current?.abort()
    abort.current = new AbortController()
    const { signal } = abort.current
    const ask = (question, show) =>
      question(signal).then(
        (answer) => {
          if (!signal.aborted) show(answer)
        },
        () => {},
      )
    ask(getProgress, setProgress)
    ask(getNotifications, (answer) => dispatch({ news: answer }))
  }, [])

  useEffect(() => {
    refresh()
    const stop = listenToNotifications(
      (answer) => {
        dispatch({ news: answer })
        refresh()
      },
      (isConnected) => {
        // Something may have happened while there was no connection
        if (isConnected) refresh()
      },
    )
    return () => {
      stop()
      abort.current.abort()
    }
  }, [refresh])

  const value = useMemo(
    () => ({
      progress,
      news,
      newest,
      newRank,
      refresh,
      async markAsRead() {
        if (!news?.unread) return
        dispatch({ news: await readNotifications(newest) })
      },
      closeNewRank: () => dispatch({ newRank: null }),
    }),
    [progress, news, newest, newRank, refresh],
  )

  return <ProgressContext value={value}>{children}</ProgressContext>
}

function reduce(state, change) {
  if ('newRank' in change) return { ...state, newRank: change.newRank }
  const { news } = change
  // Answers can overtake each other
  if (state.news && Date.parse(news.serverTime) < Date.parse(state.news.serverTime)) return state
  const newest = Math.max(state.newest ?? 0, news.items[0]?.id ?? 0)
  // What was there before this visit is not worth a celebration any more
  const justNow = state.news ? news.items.filter(({ id }) => id > state.newest) : []
  const withRank = justNow.find(({ payload }) => payload.reward?.newRank)
  return { news, newest, newRank: withRank?.payload.reward.newRank ?? state.newRank }
}
