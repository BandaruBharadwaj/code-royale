import { api, publicApi } from './client.js'

// Unless it says something else, each of these answers with { accessToken, expiresInSeconds, user }

export async function register(account) {
  return (await publicApi.post('/auth/register', account)).data
}

export async function login(credentials) {
  return (await publicApi.post('/auth/login', credentials)).data
}

/** Creates an account without email and password. Only this browser can use it. */
export async function playAsGuest() {
  return (await publicApi.post('/auth/guest')).data
}

/** Gives the guest who is signed in an email and a password. The answer is only the user. */
export async function signUpGuest(account) {
  return (await api.post('/users/me/account', account)).data
}

/** Works only while the browser still has the sign-in cookie. */
export async function refresh() {
  return (await publicApi.post('/auth/refresh')).data
}

export async function logout() {
  await publicApi.post('/auth/logout')
}
