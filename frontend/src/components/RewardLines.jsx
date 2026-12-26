import { describeSource, RANKS } from './progressLabels.js'
import './RewardLines.css'

/** Everything a reward consists of, and what it has changed. */
export default function RewardLines({ reward: { lines, newLevel, newRank } }) {
  return (
    <ul className="reward-lines">
      {lines.map((line) => (
        <li key={line.source + line.name}>
          {describeSource(line)} <span>+{line.xp} XP</span>
        </li>
      ))}
      {newLevel && <li className="reward-lines__new">You are now level {newLevel}</li>}
      {newRank && <li className="reward-lines__new">Your new rank: {RANKS[newRank]}</li>}
    </ul>
  )
}
