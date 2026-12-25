import { api } from './client.js'

export async function getPlayer(username, signal) {
  return (await api.get(`/players/${encodeURIComponent(username)}`, { signal })).data
}

/** Fields that are missing in `changes` stay as they are. */
export async function updateMyProfile(changes) {
  return (await api.patch('/users/me', changes)).data
}
