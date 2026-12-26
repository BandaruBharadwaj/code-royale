import { api } from './client.js'

/** XP, level, rank, coins and the days in a row. */
export async function getProgress(signal) {
  return (await api.get('/users/me/progress', { signal })).data
}

/** All achievements and how far you have come with each of them. */
export async function getAchievements(signal) {
  return (await api.get('/achievements', { signal })).data
}

/** The achievements that a player has unlocked, the newest first. */
export async function getAchievementsOf(username, signal) {
  return (await api.get(`/players/${encodeURIComponent(username)}/achievements`, { signal })).data
}

/** Your newest notifications, as { unread, items, serverTime }. */
export async function getNotifications(signal) {
  return (await api.get('/notifications', { signal })).data
}

/** Marks a notification and all older ones as read. Answers with the list. */
export async function readNotifications(upTo) {
  return (await api.post('/notifications/read', { upTo })).data
}

/** Your coins and all avatars with their prices. */
export async function getAvatars(signal) {
  return (await api.get('/users/me/avatars', { signal })).data
}

export async function buyAvatar(key) {
  return (await api.post(`/users/me/avatars/${key}`)).data
}
