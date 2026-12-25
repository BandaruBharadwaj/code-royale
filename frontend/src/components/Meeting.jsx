import { useCallback, useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { getBattle, leaveBattle, pressReady } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import { describeEnd } from './battleEnd.js'
import Difficulty from './Difficulty.jsx'
import InviteLink from './InviteLink.jsx'
import PageState from './PageState.jsx'
import { formatClock, useSecondsUntil } from './time.js'
import { usePolled } from './usePolled.js'
import { useTitle } from './useTitle.js'
import Versus from './Versus.jsx'
import './Meeting.css'

const ASK_EVERY_MS = 1000

const isOver = (battle) => battle.status === 'CANCELLED'

/**
 * From the lobby to the start of the battle. `renderEnd` can show something else when the
 * battle does not take place.
 */
export default function Meeting({ battleId, renderEnd }) {
  const load = useCallback((signal) => getBattle(battleId, signal), [battleId])
  const { data: battle, error, problem, update } = usePolled(load, ASK_EVERY_MS, isOver)

  if (!battle) return <PageState error={error ?? problem} title="No battle to show" />
  if (isOver(battle)) return renderEnd?.(battle) || <End battle={battle} />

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
  const heading = {
    LOBBY: 'Invite your friend',
    READY_CHECK: `${opponent?.displayName} is here`,
    COUNTDOWN: 'Get ready',
  }[status]
  useTitle(mustPressReady || status === 'COUNTDOWN' ? `${heading}!` : null)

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
        {status === 'COUNTDOWN' ? <Countdown battle={battle} /> : <TimeLeft key={status} battle={battle} />}
      </Versus>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {status !== 'COUNTDOWN' && (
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
      )}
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

function Countdown({ battle }) {
  const seconds = useSecondsUntil(battle.startsAt, battle.clockAhead)
  return (
    <p className="versus__clock versus__clock--start" role="timer" key={seconds}>
      {seconds}
    </p>
  )
}

function End({ battle }) {
  const { you, opponent } = battle
  const wasCertain = you.state === 'READY' && opponent?.state === 'READY'
  return (
    <main className="meeting wrap">
      <div role="alert">
        <h1>{wasCertain ? 'This is where the battle begins' : 'No battle this time'}</h1>
        <p className="meeting__text">
          {wasCertain
            ? `You and ${opponent.displayName} are ready, and the server has chosen a question. ` +
              'The battle room is what we build next.'
            : describeEnd(battle)}
        </p>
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
