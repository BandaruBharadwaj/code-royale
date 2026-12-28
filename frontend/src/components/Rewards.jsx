import RewardLines from './RewardLines.jsx'
import './Rewards.css'

/** What the battle has changed for you. */
export default function Rewards({ result: { reward, you }, name, isPractice }) {
  return (
    <div>
      {you.ratingBefore === null && (
        <p className="rewards__none">
          {isPractice
            ? 'Battles against the computer are practice, so they change neither your rating nor your results.'
            : `You and ${name} have already played three battles within 24 hours. This one was only for fun: it changes neither your rating nor your results.`}
        </p>
      )}
      <dl className="rewards">
        {(you.ratingBefore !== null || reward.xp > 0) && (
          <div>
            <dt>XP</dt>
            <dd className={reward.xp > 0 ? 'rewards__xp' : undefined}>+{reward.xp}</dd>
          </div>
        )}
        {you.ratingBefore !== null && <Rating before={you.ratingBefore} after={you.ratingAfter} />}
      </dl>
      {hasMoreThanTheBattle(reward) && <RewardLines reward={reward} />}
    </div>
  )
}

/** Otherwise the sum says it all. */
const hasMoreThanTheBattle = ({ lines, newLevel, newRank }) =>
  Boolean(newLevel || newRank || lines.some(({ source }) => source !== 'BATTLE'))

function Rating({ before, after }) {
  const change = after - before
  return (
    <div>
      <dt>Rating</dt>
      <dd>
        {before} → {after}{' '}
        <span className={`rewards__change ${change > 0 ? 'rewards__change--up' : ''}`}>({describeChange(change)})</span>
      </dd>
    </div>
  )
}

function describeChange(change) {
  if (change === 0) return 'no change'
  // A real minus sign is as wide as the plus
  return change > 0 ? `+${change}` : `−${-change}`
}
