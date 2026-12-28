/**
 * Keeps unfinished solutions in this browser, separately for every player. Some browsers
 * forbid that, for example in private windows. Then only the reminder is missing.
 */
const keyOf = (username, slug) => `code-royale:code:${username}:${slug}`

const BATTLE = 'battle:'

export const draftKeyOfBattle = (id) => BATTLE + id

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

/** Deletes the code of all battles except one, because nobody can continue the old ones. */
export function forgetOtherBattles(username, draftKey) {
  try {
    const others = Object.keys(localStorage).filter(
      (key) => key.startsWith(keyOf(username, BATTLE)) && key !== keyOf(username, draftKey),
    )
    others.forEach((key) => localStorage.removeItem(key))
  } catch {
    // Then nothing was saved either
  }
}

/** Guests get a new name when they sign up, and their unfinished solutions belong to it. */
export function moveCode(from, to) {
  try {
    const start = keyOf(from, '')
    Object.keys(localStorage)
      .filter((key) => key.startsWith(start))
      .forEach((key) => {
        localStorage.setItem(keyOf(to, key.slice(start.length)), localStorage.getItem(key))
        localStorage.removeItem(key)
      })
  } catch {
    // Then the old solutions are missing, but nothing else
  }
}

export function forgetCode(username, slug) {
  try {
    localStorage.removeItem(keyOf(username, slug))
  } catch {
    // Then nothing was saved either
  }
}
