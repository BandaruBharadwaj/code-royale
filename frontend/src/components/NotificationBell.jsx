import { useEffect, useRef, useState } from 'react'

import { useProgress } from '../progress/progress.js'
import Notification from './Notification.jsx'
import './NotificationBell.css'

const TIME = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit' })

/** The number of unread notifications. A click shows the list and marks everything as read. */
export default function NotificationBell() {
  const { news, markAsRead } = useProgress()
  // The ids that were unread when the list was opened, or null while it is closed
  const [unread, setUnread] = useState(null)
  const place = useRef(null)
  const button = useRef(null)
  const isOpen = unread !== null
  const number = news?.unread ?? 0

  useEffect(() => {
    if (!isOpen) return undefined
    const closeOutside = (event) => {
      if (!place.current.contains(event.target)) setUnread(null)
    }
    document.addEventListener('pointerdown', closeOutside)
    document.addEventListener('focusin', closeOutside)
    return () => {
      document.removeEventListener('pointerdown', closeOutside)
      document.removeEventListener('focusin', closeOutside)
    }
  }, [isOpen])

  function toggle() {
    if (isOpen) {
      setUnread(null)
      return
    }
    setUnread((news?.items ?? []).filter((item) => !item.read).map((item) => item.id))
    // If it fails, they are simply still unread the next time
    markAsRead().catch(() => {})
  }

  function closeWithKeyboard(event) {
    if (event.key !== 'Escape' || !isOpen) return
    setUnread(null)
    button.current.focus()
  }

  return (
    <div className="bell" ref={place} onKeyDown={closeWithKeyboard}>
      <button
        className="bell__button"
        type="button"
        ref={button}
        aria-expanded={isOpen}
        aria-label={number > 0 ? `Notifications, ${number} new` : 'Notifications'}
        onClick={toggle}
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M12 3a6 6 0 0 0-6 6v4l-2 4h16l-2-4V9a6 6 0 0 0-6-6zM9.5 19a2.5 2.5 0 0 0 5 0z" fill="currentColor" />
        </svg>
        {number > 0 && <span aria-hidden="true">{number > 99 ? '99+' : number}</span>}
      </button>
      {isOpen && (
        <section className="bell__list" aria-label="Notifications">
          {news?.items.length > 0 ? (
            <ul>
              {news.items.map((item) => (
                <li key={item.id} data-new={unread.includes(item.id) || !item.read}>
                  <Notification item={item}>
                    <time dateTime={item.createdAt}>{TIME.format(new Date(item.createdAt))}</time>
                  </Notification>
                </li>
              ))}
            </ul>
          ) : (
            <p>{news ? 'Nothing yet. Solve a question to get your first reward.' : 'They could not be loaded.'}</p>
          )}
        </section>
      )}
    </div>
  )
}
