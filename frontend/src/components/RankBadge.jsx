import { RANKS } from './progressLabels.js'
import './RankBadge.css'

const ORDER = Object.keys(RANKS)

/** One stripe for each rank. Decorative: the name of the rank always stands next to it. */
export default function RankBadge({ rank, size = 'medium' }) {
  const stripes = ORDER.indexOf(rank) + 1
  const top = 24 - (stripes - 1) * 3
  return (
    <svg className={`rank-badge rank-badge--${size}`} viewBox="0 0 48 48" aria-hidden="true">
      <path className="rank-badge__shield" d="M4 4h32l8 8v32H4z" />
      {ORDER.slice(0, stripes).map((key, index) => (
        <path key={key} className="rank-badge__stripe" d={`M12 ${top + index * 6 + 4}l12-7 12 7`} />
      ))}
    </svg>
  )
}
