import { createContext, use } from 'react'

export const ProgressContext = createContext(null)

/**
 * What the player has collected, always up to date. Only for pages inside MembersOnly.
 * - progress: the answer of getProgress, or null while it is not known
 * - news: the answer of getNotifications, or null while it is not known
 * - newest: the id of the newest notification, or null while it is not known
 * - newRank: a rank that was reached just now and not shown yet, otherwise null
 * - refresh: asks the server again
 * - markAsRead: for all notifications in the list
 * - closeNewRank: when the player has seen it
 */
export function useProgress() {
  return use(ProgressContext)
}
