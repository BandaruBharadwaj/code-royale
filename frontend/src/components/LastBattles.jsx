import { Link } from 'react-router'

import { getLastBattles } from '../api/battles.js'
import Avatar from './Avatar.jsx'
import { TITLES } from './battleEnd.js'
import { DIFFICULTIES } from './questionLabels.js'
import { useLoaded } from './useLoaded.js'
import './LastBattles.css'

const DAY = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'short' })

/** Your last battles with the way to their replays. Left out if there are none or if they cannot be loaded. */
export default function LastBattles() {
  const { data: battles } = useLoaded(getLastBattles)

  if (!battles?.length) return null
  return (
    <section className="last-battles">
      <h2>Your last battles</h2>
      <ul>
        {battles.map((battle) => (
          <li key={battle.id} data-outcome={battle.outcome}>
            <Avatar avatarKey={battle.opponentAvatarKey} size="small" />
            <div>
              <p>
                <strong>{TITLES[battle.outcome]}</strong> against {battle.opponentName}
              </p>
              <p className="last-battles__facts">
                {battle.questionTitle}, {DIFFICULTIES[battle.difficulty]},{' '}
                <time dateTime={battle.completedAt}>{DAY.format(new Date(battle.completedAt))}</time>
              </p>
            </div>
            <p className="last-battles__points">
              {battle.points} : {battle.opponentPoints}
              <span>{describeRating(battle)}</span>
            </p>
            <Link
              className="button button--quiet"
              to={`/battle/${battle.id}/replay`}
              aria-label={`Replay of ${battle.questionTitle} against ${battle.opponentName}`}
            >
              Replay
            </Link>
          </li>
        ))}
      </ul>
    </section>
  )
}

function describeRating({ matchType, ratingChange }) {
  if (matchType === 'COMPUTER') return 'Practice'
  if (ratingChange === null) return 'Just for fun'
  // A real minus sign is as wide as the plus
  return `Rating ${ratingChange < 0 ? '−' : '+'}${Math.abs(ratingChange)}`
}
