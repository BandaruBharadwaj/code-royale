import { api, SANDBOX_TIMEOUT } from './client.js'

const ASK_AGAIN_AFTER_MS = 500
const UNFINISHED = ['QUEUED', 'RUNNING']

/** The slugs of the questions that you have solved in practice. */
export async function listSolved(signal) {
  return (await api.get('/practice/solved', { signal })).data
}

/** Tries code on the public tests. */
export async function runCode(slug, sourceCode, signal) {
  const path = `/questions/${encodeURIComponent(slug)}/run`
  return (await api.post(path, { sourceCode }, { signal, timeout: SANDBOX_TIMEOUT })).data
}

/** Sends code for judging with all tests and waits for the verdict. */
export async function submitCode(slug, sourceCode, signal) {
  // The server recognises the key, so a request that is sent again does not count twice
  const headers = { 'Idempotency-Key': crypto.randomUUID() }
  const path = `/questions/${encodeURIComponent(slug)}/submissions`
  let submission = (await api.post(path, { sourceCode }, { signal, headers })).data
  while (UNFINISHED.includes(submission.status)) {
    await new Promise((resolve) => setTimeout(resolve, ASK_AGAIN_AFTER_MS))
    submission = (await api.get(`/submissions/${submission.id}`, { signal })).data
  }
  return submission
}
