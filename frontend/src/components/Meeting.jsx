import { useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'

import { leaveBattle, pressReady } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import { describeEnd } from './battleEnd.js'
import Difficulty from './Difficulty.jsx'
import InviteLink from './InviteLink.jsx'
import PageState from './PageState.jsx'
import { formatClock, useSecondsUntil } from './time.js'
import { useBattle } from './useBattle.js'
import { useTitle } from './useTitle.js'
import Versus from './Versus.jsx'
import './Meeting.css'

const BEFORE_THE_BATTLE = ['LOBBY', 'READY_CHECK']

/**
 * From the lobby until both players are ready. Then the page of the battle takes over. `renderEnd`
 * can show something else when the battle does not take place.
 */
export default function Meeting({ battleId, renderEnd }) {
  const { data: battle, error, problem, update } = useBattle(battleId)

  if (!battle) return <PageState error={error ?? problem} title="No battle to show" />
  if (battle.status === 'CANCELLED') return renderEnd?.(battle) || <NoBattle battle={battle} />
  if (!BEFORE_THE_BATTLE.includes(battle.status)) return <Navigate to={`/battle/${battle.id}`} replace />

  return (
    <main className="meeting wrap">
      {problem && (
        <p className="form-error" role="alert">
          {problem}
        </p>
      )}
      <Open battle={battle} update={update} />
    </main>
  )
}

function Open({ battle, update }) {
  const navigate = useNavigate()
  const [error, setError] = useState(null)
  const [sending, setSending] = useState(false)
  const { status, you, opponent } = battle
  const mustPressReady = status === 'READY_CHECK' && you.state !== 'READY'
  const heading = status === 'LOBBY' ? 'Invite your friend' : `${opponent.displayName} is here`
  useTitle(mustPressReady ? `${heading}!` : null)

  async function send(action, onDone) {
    if (sending) return
    setSending(true)
    setError(null)
    try {
      onDone(await action(battle.id))
    } catch (reason) {
      setError(describeError(reason).message)
    } finally {
      setSending(false)
    }
  }

  return (
    <>
      <div role="status">
        <h1>{heading}</h1>
      </div>
      <p className="meeting__facts">
        <Difficulty level={battle.difficulty} />
      </p>
      {status === 'LOBBY' && <InviteLink code={battle.inviteCode} />}
      <Versus you={you} opponent={opponent} showStates={status !== 'LOBBY'}>
        <TimeLeft battle={battle} />
      </Versus>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="meeting__actions">
        {mustPressReady && (
          <button
            className="button"
            type="button"
            autoFocus
            aria-disabled={sending}
            onClick={() => send(pressReady, update)}
          >
            I am ready
          </button>
        )}
        <button
          className="button button--quiet"
          type="button"
          aria-disabled={sending}
          onClick={() => send(leaveBattle, () => navigate('/arena'))}
        >
          {status === 'LOBBY' ? 'Close lobby' : 'Leave'}
        </button>
        <p role="status">
          {status === 'LOBBY' && 'Keep this page open. It shows when your friend is here.'}
          {status === 'READY_CHECK' && !mustPressReady && `Waiting for ${opponent.displayName}…`}
        </p>
      </div>
    </>
  )
}

function TimeLeft({ battle }) {
  const seconds = useSecondsUntil(battle.expiresAt, battle.clockAhead)
  return (
    <>
      <p className="versus__clock" role="timer">
        {formatClock(seconds)}
      </p>
      <p className="versus__hint">{battle.status === 'LOBBY' ? 'until the lobby closes' : 'to press Ready'}</p>
    </>
  )
}

export function NoBattle({ battle }) {
  return (
    <main className="meeting wrap">
      <div role="alert">
        <h1>No battle this time</h1>
        <p className="meeting__text">{describeEnd(battle)}</p>
      </div>
      <div className="meeting__actions">
        <Link className="button" to="/arena">
          Back to the arena
        </Link>
        <Link className="button button--quiet" to="/practice">
          Practise
        </Link>
      </div>
    </main>
  )
}
