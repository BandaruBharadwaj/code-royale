import './Rewards.css'

/** What the battle has changed for you. */
export default function Rewards({ result: { xp, you }, name }) {
  if (you.ratingBefore === null) {
    return (
      <p className="rewards__none">
        You and {name} have already played three battles within 24 hours. This one was only for fun: it changes neither
        your rating nor your XP.
      </p>
    )
  }
  const change = you.ratingAfter - you.ratingBefore
  return (
    <dl className="rewards">
      <div>
        <dt>XP</dt>
        <dd className={xp > 0 ? 'rewards__xp' : undefined}>+{xp}</dd>
      </div>
      <div>
        <dt>Rating</dt>
        <dd>
          {you.ratingBefore} → {you.ratingAfter}{' '}
          <span className={`rewards__change ${change > 0 ? 'rewards__change--up' : ''}`}>({describeChange(change)})</span>
        </dd>
      </div>
    </dl>
  )
}

function describeChange(change) {
  if (change === 0) return 'no change'
  // A real minus sign is as wide as the plus
  return change > 0 ? `+${change}` : `−${-change}`
}
