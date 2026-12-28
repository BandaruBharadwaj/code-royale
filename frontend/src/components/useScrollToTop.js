import { useEffect } from 'react'
import { useLocation, useNavigationType } from 'react-router'

/** Every new page starts at its top. After going back, the browser itself returns to the old place. */
export function useScrollToTop() {
  const { pathname } = useLocation()
  const kind = useNavigationType()

  useEffect(() => {
    if (kind !== 'POP') window.scrollTo({ top: 0, behavior: 'instant' })
  }, [pathname, kind])
}
