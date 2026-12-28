/** Seconds from the start of the battle until `time`. */
const secondsAt = (replay, time) => (Date.parse(time) - Date.parse(replay.startsAt)) / 1000

/** The battle as { seconds, you, opponent }, where every code knows its second and what was sent before it. */
export function readReplay(replay) {
  const read = (side) => ({
    ...side,
    codes: side.codes.map((code, index) => ({
      ...code,
      second: secondsAt(replay, code.receivedAt),
      before: index > 0 ? side.codes[index - 1].sourceCode : null,
    })),
  })
  const you = read(replay.you)
  const opponent = read(replay.opponent)
  const last = Math.max(0, ...[...you.codes, ...opponent.codes].map((code) => code.second))
  // A code can arrive in the very moment in which the battle ends
  return { seconds: Math.max(1, last, secondsAt(replay, replay.endedAt)), you, opponent }
}

/** How many codes the player had sent at this second. */
export const countCodes = ({ codes }, second) => codes.filter((code) => code.second <= second).length

/** The moments worth a look: the start, every code and the end. */
export function findMoments({ seconds, you, opponent }) {
  const moments = [0, ...[...you.codes, ...opponent.codes].map((code) => code.second), seconds]
  return [...new Set(moments)].sort((one, other) => one - other)
}

/**
 * The points of a player as a line of steps, for an SVG path. x goes from 0 to 100 and y from 0 (all points) to 100
 * (no points).
 */
export function drawPoints({ codes }, seconds) {
  const steps = codes.map((code) => `H ${percent(code.second, seconds)} V ${100 - code.points / 10}`)
  return `M 0 100 ${steps.join(' ')} H 100`
}

export const percent = (second, seconds) => Math.round((second / seconds) * 10_000) / 100
