/**
 * The example match on the landing page. The scores follow docs/04-scoring.md exactly:
 * Asha solves it at 8:00 after one wrong submission: 800 + (72 - 10) + 80 = 942.
 * Ben has two wrong submissions, so the most he could still reach is 800 + 80 + 52 = 932.
 * He cannot win any more, and the battle ends.
 */
export const BATTLE_SECONDS = 20 * 60
export const END_SECOND = 8 * 60
export const TESTS = 10

export const EVENTS = [
  { at: 185, player: 'ben', passed: 4, text: 'Ben passes 4 of 10' },
  { at: 280, player: 'asha', passed: 6, text: 'Asha passes 6 of 10' },
  { at: 380, player: 'ben', passed: 8, text: 'Ben passes 8 of 10' },
  { at: 480, player: 'asha', passed: 10, text: 'Asha passes all 10' },
]

export const FINAL_SCORE = { asha: 942, ben: 617 }

/** What the arena shows after this many seconds of battle time. */
export function battleAt(second) {
  const now = Math.min(Math.max(second, 0), END_SECOND)
  const feed = EVENTS.filter((event) => event.at <= now)
  const passedBy = (player) => feed.findLast((event) => event.player === player)?.passed ?? 0

  return {
    secondsLeft: BATTLE_SECONDS - now,
    asha: passedBy('asha'),
    ben: passedBy('ben'),
    feed,
    progress: now / END_SECOND,
    finished: now === END_SECOND,
  }
}

export function formatClock(totalSeconds) {
  const seconds = Math.ceil(totalSeconds)
  const minutes = Math.floor(seconds / 60)
  return `${String(minutes).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`
}
