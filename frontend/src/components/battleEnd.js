/** Why a battle did not take place. */
export function describeEnd({ you, opponent }) {
  if (!opponent) return you.state === 'LEFT' ? 'You closed this lobby.' : 'Nobody joined within 10 minutes.'
  if (you.state === 'LEFT') return 'You left.'
  if (opponent.state === 'LEFT') return `${opponent.displayName} left.`
  if (you.state !== 'READY') return 'You did not press Ready in time.'
  if (opponent.state === 'READY') return 'Our server was not available at that time. Please start a new battle.'
  return `${opponent.displayName} did not press Ready in time.`
}

export const TITLES = { WIN: 'Victory', DRAW: 'Draw', LOSS: 'Defeat' }

/** How a battle ended that did take place, as { title, text }. */
export function describeResult({ status, you, opponent, result }) {
  const name = opponent.displayName
  if (status === 'VOID') {
    return {
      title: 'This battle does not count',
      text: 'The sandbox that checks code failed, so nobody can say who was better. Nobody loses anything.',
    }
  }
  if (result) return { title: TITLES[result.outcome], text: explain(result, name) }
  if (status === 'EVALUATING') return { title: 'The battle is over', text: 'The last code is still being checked…' }
  // Battles from the time before there were points
  if (you.state === 'SURRENDERED') return { title: 'You surrendered', text: `${name} won this battle.` }
  if (opponent.state === 'SURRENDERED') return { title: 'You won', text: `${name} surrendered.` }
  return { title: 'The battle is over', text: 'It took place before there were points, so nobody has won.' }
}

function explain({ outcome, endReason, you, opponent }, name) {
  const hasWon = outcome === 'WIN'
  if (endReason === 'SURRENDER') return hasWon ? `${name} surrendered.` : 'You surrendered.'
  if (outcome === 'DRAW') {
    const how = you.total === 0 ? 'nobody has passed a test' : 'you both have the same points'
    return endReason === 'DEADLINE' ? `Time is up, and ${how}.` : `All submissions are used up, and ${how}.`
  }
  const winner = hasWon ? 'you' : name
  if (you.total === opponent.total) {
    return `You both have the same points, but ${hasWon ? 'your solution' : `the solution of ${name}`} arrived first.`
  }
  const more = `${winner} ${hasWon ? 'have' : 'has'} more points.`
  if (hasSolved(you) && hasSolved(opponent)) return `Both of you solved it, and ${more}`
  if (endReason === 'DEADLINE') return `Time is up, and ${more}`
  return hasWon ? `You solved it, and ${name} can no longer catch up.` : `${name} solved it, and you can no longer catch up.`
}

const hasSolved = ({ correctness }) => correctness === 800

/** When the battle ends: early if nobody can catch up any more, otherwise at the deadline. */
export const endOf = ({ clinchedAt, deadlineAt }) => clinchedAt ?? deadlineAt

/** The most tests that one of a player's submissions has passed. */
export const bestOf = ({ attempts }) => Math.max(0, ...attempts.map((attempt) => attempt.testsPassed ?? 0))

export const countTests = ({ examples, hiddenTests }) => examples.length + hiddenTests
