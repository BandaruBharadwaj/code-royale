import { useEffect } from 'react'

const NORMAL = 'Code Royale'

/** Shows a text in the browser tab, for players who are looking at another tab. */
export function useTitle(title) {
  useEffect(() => {
    document.title = title ? `${title} | ${NORMAL}` : NORMAL
    return () => {
      document.title = NORMAL
    }
  }, [title])
}
