import { api } from './client.js'

/** The ranking of a month needs the month, for example 2026-12. Without it, it is the current one. */
export async function getLeaderboard(board, month, signal) {
  return (await api.get('/leaderboards', { params: { board, month: month ?? undefined }, signal })).data
}
