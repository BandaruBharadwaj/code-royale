import { useEffect, useState } from 'react'

const TICK_MS = 200

export function formatClock(totalSeconds) {
  const seconds = Math.ceil(totalSeconds)
  const minutes = Math.floor(seconds / 60)
  return `${String(minutes).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`
}

/** The current time on the server. `clockAhead` comes with every answer about battles. */
export function useServerTime(clockAhead) {
  const [now, setNow] = useState(Date.now)

  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), TICK_MS)
    return () => clearInterval(timer)
  }, [])

  return now + clockAhead
}

/** Whole seconds until a time on the server's clock, never below 0. */
export function useSecondsUntil(time, clockAhead) {
  const now = useServerTime(clockAhead)
  return Math.max(0, Math.ceil((Date.parse(time) - now) / 1000))
}
