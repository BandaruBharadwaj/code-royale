import { api, SANDBOX_TIMEOUT } from './client.js'

const TRY_AGAIN_AFTER_MS = 1000

/** Long enough for a restart of the server. Then the player can press the button again. */
const TRY_FOR_MS = 120_000

/** Remembers how far the server's clock is ahead of this computer's, so that countdowns are right. */
export function withClock({ data }) {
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

/** Tries code on the public tests. The opponent does not notice. */
export async function runInBattle(id, sourceCode, signal) {
  return (await api.post(`/battles/${id}/run`, { sourceCode }, { signal, timeout: SANDBOX_TIMEOUT })).data
}

/**
 * Sends code for judging and returns the battle. If the connection is lost, it tries again. The
 * server recognises the key, so the code never counts twice. `onProblem` is called when that starts.
 */
export async function submitInBattle(id, sourceCode, { signal, onProblem }) {
  const headers = { 'Idempotency-Key': crypto.randomUUID() }
  const lastTry = Date.now() + TRY_FOR_MS
  for (;;) {
    try {
      return withClock(await api.post(`/battles/${id}/submissions`, { sourceCode }, { signal, headers }))
    } catch (error) {
      const isRefused = error.response && error.response.status < 500
      if (signal.aborted || isRefused || Date.now() >= lastTry) throw error
      onProblem()
      await new Promise((resolve) => setTimeout(resolve, TRY_AGAIN_AFTER_MS))
    }
  }
}

export async function surrender(id) {
  return withClock(await api.post(`/battles/${id}/surrender`))
}

/** Starts a battle against the computer. Its countdown is already running. */
export async function startAgainstComputer(difficulty) {
  return withClock(await api.post('/battles/computer', { difficulty }))
}

/** Your last battles that have a result, the newest first. */
export async function getLastBattles(signal) {
  return (await api.get('/battles', { signal })).data
}

/** What both players have sent in a battle that is over. */
export async function getReplay(id, signal) {
  return (await api.get(`/battles/${id}/replay`, { signal })).data
}

/**
 * Opens a lobby for both players of a battle that is over, or joins it if the other one was faster.
 * Against the computer, the next battle starts at once.
 */
export async function askForRematch(id) {
  return withClock(await api.post(`/battles/${id}/rematch`))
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
