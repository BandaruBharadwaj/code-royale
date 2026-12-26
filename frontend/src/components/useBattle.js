import { useCallback, useEffect, useState } from 'react'

import { getBattle } from '../api/battles.js'
import { listenToBattles } from '../api/live.js'
import { endOf } from './battleEnd.js'
import { usePolled } from './usePolled.js'

/** The server tells us about changes. We only ask in case a message was lost. */
const ASK_WHILE_LIVE_MS = 5000

const ASK_WITHOUT_LIVE_MS = 1000

/** The server's timer may be a little behind, but it checks the time when we ask. */
const AFTER_THE_MOMENT_MS = 50

const isOver = ({ status }) => ['CANCELLED', 'COMPLETED', 'VOID'].includes(status)

/** A battle that is always up to date, also after the connection was lost. Returns the same as usePolled. */
export function useBattle(id) {
  const [isLive, setIsLive] = useState(false)
  const load = useCallback((signal) => getBattle(id, signal), [id])
  const answer = usePolled(load, isLive ? ASK_WHILE_LIVE_MS : ASK_WITHOUT_LIVE_MS, isOver)
  const { data: battle, error, update, askNow } = answer
  // After the end, the opponent may still ask for a rematch
  const isClosed = Boolean(error || battle?.status === 'CANCELLED')

  useEffect(() => {
    if (isClosed) return undefined
    return listenToBattles((news) => {
      if (news.id === id) update(news)
    }, setIsLive)
  }, [id, isClosed, update])

  // Both players should see the question at the same moment, so nobody waits for a message
  const next = { COUNTDOWN: battle?.startsAt, IN_PROGRESS: battle && endOf(battle) }[battle?.status]
  const nextMoment = next ? Date.parse(next) - battle.clockAhead : null
  useEffect(() => {
    if (nextMoment === null) return undefined
    const timer = setTimeout(askNow, nextMoment - Date.now() + AFTER_THE_MOMENT_MS)
    return () => clearTimeout(timer)
  }, [nextMoment, askNow])

  return answer
}
