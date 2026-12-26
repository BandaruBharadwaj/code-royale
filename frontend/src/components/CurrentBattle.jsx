import { Link } from 'react-router'

import { getCurrentBattle } from '../api/battles.js'
import { useLoaded } from './useLoaded.js'
import './CurrentBattle.css'

const WAITING = ['LOBBY', 'READY_CHECK']

/** Leads back to a lobby, a match or a battle that is not over. Shows nothing if there is none. */
export default function CurrentBattle() {
  const { data: battle } = useLoaded(getCurrentBattle)
  if (!battle) return null

  return (
    <p className="current-battle">
      <span>{describe(battle)}</span>
      <Link className="button button--quiet" to={addressOf(battle)}>
        {battle.status === 'LOBBY' ? 'Back to the lobby' : 'Go there'}
      </Link>
    </p>
  )
}

function addressOf({ id, status, inviteCode }) {
  if (!WAITING.includes(status)) return `/battle/${id}`
  return inviteCode ? `/battle/lobby/${inviteCode}` : '/battle/find'
}

function describe({ status, opponent }) {
  if (status === 'LOBBY') return 'Your lobby is open.'
  if (status === 'READY_CHECK') return `${opponent.displayName} is waiting for you.`
  return `Your battle against ${opponent.displayName} is running!`
}
