import { publicApi } from './client.js'

export async function isServerUp(signal) {
  try {
    const { data } = await publicApi.get('/status', { signal })
    return data?.status === 'UP'
  } catch {
    return false
  }
}
