/** Why a battle did not take place. */
export function describeEnd({ you, opponent }) {
  if (!opponent) return you.state === 'LEFT' ? 'You closed this lobby.' : 'Nobody joined within 10 minutes.'
  if (you.state === 'LEFT') return 'You left.'
  if (opponent.state === 'LEFT') return `${opponent.displayName} left.`
  if (you.state !== 'READY') return 'You did not press Ready in time.'
  if (opponent.state === 'READY') return 'Our server was not available at that time. Please start a new battle.'
  return `${opponent.displayName} did not press Ready in time.`
}

/** How a battle ended that did take place, as { title, text }. */
export function describeResult({ status, you, opponent, endedAt, deadlineAt }) {
  const name = opponent.displayName
  if (status === 'VOID') {
    return {
      title: 'This battle does not count',
      text: 'The sandbox that checks code failed, so nobody can say who was better. Nobody loses anything.',
    }
  }
  if (you.state === 'SURRENDERED') return { title: 'You surrendered', text: `${name} wins this battle.` }
  if (opponent.state === 'SURRENDERED') return { title: 'You win!', text: `${name} surrendered.` }
  const isEarly = Date.parse(endedAt) < Date.parse(deadlineAt)
  return {
    title: isEarly ? 'Both of you solved it' : 'Time is up',
    text: status === 'EVALUATING' ? null : 'Points and the winner are what we build next.',
  }
}

/** The most tests that one of a player's submissions has passed. */
export const bestOf = ({ attempts }) => Math.max(0, ...attempts.map((attempt) => attempt.testsPassed ?? 0))

export const countTests = ({ examples, hiddenTests }) => examples.length + hiddenTests
