import { useEffect, useState } from 'react'

import { useProgress } from '../progress/progress.js'
import Notification from './Notification.jsx'
import './Toasts.css'

const VISIBLE_MS = 9000

/** Shows notifications that arrive while the player is on this page. The bell keeps them for later. */
export default function Toasts() {
  const { news, newest } = useProgress()
  const [closed, setClosed] = useState([])
  // Everything that was there before belongs to the bell, or was shown at the end of a battle
  const [since, setSince] = useState(newest)
  if (since === null && newest !== null) setSince(newest)

  const items = since === null ? [] : news.items.filter(({ id, read }) => id > since && !read && !closed.includes(id))
  const close = (id) => setClosed((before) => [...before, id])
  return (
    <div className="toasts" aria-live="polite">
      {items.map((item) => (
        <Toast key={item.id} item={item} onClose={() => close(item.id)} />
      ))}
    </div>
  )
}

function Toast({ item, onClose }) {
  // Nothing disappears while somebody is reading it or about to click
  const [isHeld, setIsHeld] = useState(false)

  useEffect(() => {
    if (isHeld) return undefined
    const timer = setTimeout(onClose, VISIBLE_MS)
    return () => clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps -- a new function must not start the time again
  }, [isHeld])

  return (
    <div
      className="toast"
      data-type={item.type}
      onPointerEnter={() => setIsHeld(true)}
      onPointerLeave={() => setIsHeld(false)}
      onFocus={() => setIsHeld(true)}
      onBlur={() => setIsHeld(false)}
    >
      <Notification item={item}>
        <button type="button" aria-label="Close" onClick={onClose}>
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M6 6l12 12M18 6L6 18" stroke="currentColor" strokeWidth="2.5" />
          </svg>
        </button>
      </Notification>
    </div>
  )
}
