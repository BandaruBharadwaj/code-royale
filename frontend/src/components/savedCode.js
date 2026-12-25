/**
 * Keeps unfinished solutions in this browser, separately for every player. Some browsers
 * forbid that, for example in private windows. Then only the reminder is missing.
 */
const keyOf = (username, slug) => `code-royale:code:${username}:${slug}`

export function loadCode(username, slug) {
  try {
    return localStorage.getItem(keyOf(username, slug))
  } catch {
    return null
  }
}

/** Returns whether it worked. */
export function saveCode(username, slug, code) {
  try {
    localStorage.setItem(keyOf(username, slug), code)
    return true
  } catch {
    return false
  }
}

export function forgetCode(username, slug) {
  try {
    localStorage.removeItem(keyOf(username, slug))
  } catch {
    // Then nothing was saved either
  }
}
