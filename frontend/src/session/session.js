import { createContext, use } from 'react'

export const SessionContext = createContext(null)

/**
 * { status, user, loggedOut, register, login, logout, setUser, retry }
 *
 * status is "loading", "guest", "member" or "unreachable" (the server did not answer).
 * loggedOut is true for a guest who has just logged out on purpose.
 */
export function useSession() {
  return use(SessionContext)
}
