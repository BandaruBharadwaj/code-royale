import { Link } from 'react-router'

import { useProgress } from '../progress/progress.js'
import LevelProgress from './LevelProgress.jsx'
import { formatNumber } from './progressLabels.js'
import Streak from './Streak.jsx'
import './Collected.css'

/** Rank, level, streak and coins on your player card. Empty until they are loaded. */
export default function Collected({ username }) {
  const { progress } = useProgress()

  if (!progress) return null
  return (
    <div className="collected">
      <LevelProgress progress={progress.progress} />
      <dl>
        <div>
          <Streak streak={progress.streak} />
        </div>
        <div>
          <dt>Coins</dt>
          <dd>{formatNumber(progress.coins)}</dd>
          <dd className="collected__hint">
            You get 1 for every 10 XP. Spend them on <Link to={`/players/${username}?edit`}>avatars</Link>.
          </dd>
        </div>
      </dl>
    </div>
  )
}
