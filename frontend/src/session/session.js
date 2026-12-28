import { createContext, use } from 'react'

export const SessionContext = createContext(null)

/**
 * { status, user, loggedOut, register, login, playAsGuest, signUpGuest, logout, setUser, retry }
 *
 * status is "loading", "visitor", "member" or "unreachable" (the server did not answer).
 * A member can be a guest (user.guest), who plays without email and password.
 * loggedOut is true for a visitor who has just logged out on purpose.
 */
export function useSession() {
  return use(SessionContext)
}
