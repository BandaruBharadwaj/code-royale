import { api } from './client.js'

export async function isServerUp(signal) {
  try {
    const { data } = await api.get('/status', { signal })
    return data?.status === 'UP'
  } catch {
    return false
  }
}
