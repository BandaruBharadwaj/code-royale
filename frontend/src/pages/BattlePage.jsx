import { Navigate, useParams } from 'react-router'

import BattleOver from '../components/BattleOver.jsx'
import BattleRoom from '../components/BattleRoom.jsx'
import Countdown from '../components/Countdown.jsx'
import { NoBattle } from '../components/Meeting.jsx'
import PageState from '../components/PageState.jsx'
import { useBattle } from '../components/useBattle.js'

/** A battle from the countdown to the end. */
export default function BattlePage() {
  const { id } = useParams()
  // The key gives every battle a fresh page
  return <Battle key={id} id={id} />
}

function Battle({ id }) {
  const { data: battle, error, problem, update } = useBattle(id)

  if (!battle) return <PageState error={error ?? problem} title="No battle to show" />
  switch (battle.status) {
    case 'LOBBY':
    case 'READY_CHECK':
      return <Navigate to={battle.inviteCode ? `/battle/lobby/${battle.inviteCode}` : '/battle/find'} replace />
    case 'CANCELLED':
      return <NoBattle battle={battle} />
    case 'COUNTDOWN':
      return <Countdown battle={battle} />
    case 'IN_PROGRESS':
      return <BattleRoom battle={battle} problem={problem} update={update} />
    default:
      return <BattleOver battle={battle} problem={problem} />
  }
}
