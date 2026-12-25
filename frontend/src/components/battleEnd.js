/** Why a battle did not take place. */
export function describeEnd({ you, opponent }) {
  if (!opponent) return you.state === 'LEFT' ? 'You closed this lobby.' : 'Nobody joined within 10 minutes.'
  if (you.state === 'LEFT') return 'You left.'
  if (opponent.state === 'LEFT') return `${opponent.displayName} left.`
  if (you.state !== 'READY') return 'You did not press Ready in time.'
  return `${opponent.displayName} did not press Ready in time.`
}
