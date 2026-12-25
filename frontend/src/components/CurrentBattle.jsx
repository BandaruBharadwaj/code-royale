import { Link } from 'react-router'

import { getCurrentBattle } from '../api/battles.js'
import { useLoaded } from './useLoaded.js'
import './CurrentBattle.css'

/** Leads back to a lobby or match that is still open. Shows nothing if there is none. */
export default function CurrentBattle() {
  const { data: battle } = useLoaded(getCurrentBattle)
  if (!battle) return null

  const isFriend = battle.matchType === 'FRIEND'
  return (
    <p className="current-battle">
      <span>{describe(battle)}</span>
      <Link className="button button--quiet" to={isFriend ? `/battle/lobby/${battle.inviteCode}` : '/battle/find'}>
        {battle.status === 'LOBBY' ? 'Back to the lobby' : 'Go there'}
      </Link>
    </p>
  )
}

function describe({ status, opponent }) {
  return status === 'LOBBY' ? 'Your lobby is open.' : `${opponent.displayName} is waiting for you.`
}
