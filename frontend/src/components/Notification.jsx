import { Link } from 'react-router'

import RewardLines from './RewardLines.jsx'
import './Notification.css'

/** One entry of the notification list. `children` stand next to the headline. */
export default function Notification({ item: { type, payload }, children }) {
  const isRematch = type === 'REMATCH'
  return (
    <div className="notification">
      <div className="notification__head">
        <p>{isRematch ? `${payload.name} wants a rematch` : `+${payload.reward.xp} XP`}</p>
        {children}
      </div>
      {isRematch ? (
        <Link to={`/battle/${payload.battleId}`}>Answer</Link>
      ) : (
        <>
          <RewardLines reward={payload.reward} />
          {payload.battleId && <Link to={`/battle/${payload.battleId}`}>Show the battle</Link>}
        </>
      )}
    </div>
  )
}
