import { api } from './client.js'

export async function listQuestions(signal) {
  return (await api.get('/questions', { signal })).data
}

export async function getQuestion(slug, signal) {
  return (await api.get(`/questions/${encodeURIComponent(slug)}`, { signal })).data
}
