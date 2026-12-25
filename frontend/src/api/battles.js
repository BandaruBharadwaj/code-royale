import { api } from './client.js'

/** Remembers how far the server's clock is ahead of this computer's, so that countdowns are right. */
function withClock({ data }) {
  return data ? { ...data, clockAhead: Date.parse(data.serverTime) - Date.now() } : null
}

/** Opens a lobby for a friend. */
export async function createChallenge(difficulty) {
  return withClock(await api.post('/battles/challenges', { difficulty }))
}

/** Who invites you. It has a battleId if you are in this lobby already. */
export async function getChallenge(code, signal) {
  return withClock(await api.get(`/battles/challenges/${encodeURIComponent(code)}`, { signal }))
}

export async function joinChallenge(code) {
  return withClock(await api.post(`/battles/challenges/${encodeURIComponent(code)}/join`))
}

/** The lobby or battle you are in, or null. */
export async function getCurrentBattle(signal) {
  return withClock(await api.get('/battles/current', { signal }))
}

export async function getBattle(id, signal) {
  return withClock(await api.get(`/battles/${id}`, { signal }))
}

export async function pressReady(id) {
  return withClock(await api.post(`/battles/${id}/ready`))
}

export async function leaveBattle(id) {
  return withClock(await api.post(`/battles/${id}/leave`))
}

/** Joins the line for a random opponent. Its state is NOT_WAITING, WAITING or IN_BATTLE. */
export async function startSearch(difficulty) {
  return withClock(await api.post('/matchmaking/queue', { difficulty }))
}

/** Whoever does not ask for 10 seconds loses the place in the line. */
export async function getSearch(signal) {
  return withClock(await api.get('/matchmaking/queue', { signal }))
}

export async function stopSearch() {
  await api.delete('/matchmaking/queue')
}
