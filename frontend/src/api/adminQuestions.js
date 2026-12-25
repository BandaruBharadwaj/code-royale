import { api, SANDBOX_TIMEOUT } from './client.js'

export async function listAllQuestions(signal) {
  return (await api.get('/admin/questions', { signal })).data
}

export async function getWholeQuestion(id, signal) {
  return (await api.get(`/admin/questions/${encodeURIComponent(id)}`, { signal })).data
}

export async function createQuestion(content) {
  return (await api.post('/admin/questions', content)).data
}

export async function changeQuestion(id, content) {
  return (await api.put(`/admin/questions/${id}`, content)).data
}

/** Runs our solution on all tests. */
export async function checkSolution(id) {
  return (await api.post(`/admin/questions/${id}/verify`, null, { timeout: SANDBOX_TIMEOUT })).data
}

export async function publishQuestion(id) {
  return (await api.post(`/admin/questions/${id}/publish`)).data
}

export async function archiveQuestion(id) {
  return (await api.post(`/admin/questions/${id}/archive`)).data
}
