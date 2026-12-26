import ProgressBar from './ProgressBar.jsx'
import { formatNumber, RANKS } from './progressLabels.js'
import RankBadge from './RankBadge.jsx'
import './LevelProgress.css'

/** Your rank, your level and the way to the next ones. */
export default function LevelProgress({ progress }) {
  const { xp, level, levelStartsAt, nextLevelAt, rank, nextRank, nextRankAt } = progress
  return (
    <div className="level">
      <div className="level__head">
        <RankBadge rank={rank} />
        <div>
          <p className="level__rank">{RANKS[rank]}</p>
          <p>
            Level {level}, {formatNumber(xp)} XP
          </p>
        </div>
      </div>
      <ProgressBar label={`Level ${level + 1}`} value={xp - levelStartsAt} max={nextLevelAt - levelStartsAt} />
      <p>
        {formatNumber(nextLevelAt - xp)} XP to level {level + 1}
        {nextRank && `. The rank ${RANKS[nextRank]} begins at ${formatNumber(nextRankAt)} XP.`}
      </p>
    </div>
  )
}
