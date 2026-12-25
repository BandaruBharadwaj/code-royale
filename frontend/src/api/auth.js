import { publicApi } from './client.js'

// Each of these answers with { accessToken, expiresInSeconds, user }

export async function register(account) {
  return (await publicApi.post('/auth/register', account)).data
}

export async function login(credentials) {
  return (await publicApi.post('/auth/login', credentials)).data
}

/** Works only while the browser still has the sign-in cookie. */
export async function refresh() {
  return (await publicApi.post('/auth/refresh')).data
}

export async function logout() {
  await publicApi.post('/auth/logout')
}
