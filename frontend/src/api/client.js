import axios from 'axios'

const settings = { baseURL: '/api/v1', timeout: 10_000 }

/** Code can wait in a line before it runs, so requests that wait for it need more time. */
export const SANDBOX_TIMEOUT = 60_000

/** For requests that need no sign-in, including signing in itself. */
export const publicApi = axios.create(settings)

/** For everything else. It adds the access token and renews it when it has expired. */
export const api = axios.create(settings)

// Kept in memory only. In localStorage, any injected script could steal it.
let access = { token: null, username: null }
let renewSession = null

export function setAccess(token, username) {
  access = { token, username }
}

/** The session tells the client how to get a new token. It returns false if that failed. */
export function setRenewSession(renew) {
  renewSession = renew
}

/** For the live connection, which does not use the requests of this file. */
export async function getAccessToken({ renew }) {
  if (renew) await renewSession?.()
  return access.token
}

api.interceptors.request.use((request) => {
  if (access.token) request.headers.set('Authorization', `Bearer ${access.token}`)
  request.sentBy ??= access.username
  return request
})

api.interceptors.response.use(undefined, async (error) => {
  const request = error.config
  if (error.response?.status === 401 && !request.wasRepeated && (await renewSession?.())) {
    // All tabs share one sign-in. If someone else signed in in another tab, this request must
    // not be repeated in their name.
    if (request.sentBy === access.username) return api.request({ ...request, wasRepeated: true })
  }
  throw error
})
