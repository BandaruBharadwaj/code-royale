import { useEffect, useState } from 'react'

import { surrender } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import { useSession } from '../session/session.js'
import { bestOf, countTests, endOf } from './battleEnd.js'
import BattleFeed from './BattleFeed.jsx'
import PlayerProgress from './PlayerProgress.jsx'
import { draftKeyOfBattle, forgetOtherBattles } from './savedCode.js'
import { formatClock, useSecondsUntil } from './time.js'
import { useBattleCode } from './useBattleCode.js'
import { useTitle } from './useTitle.js'
import Workbench from './Workbench.jsx'
import './BattleRoom.css'

const SHORT_SECONDS = 60

/** The battle while the time is running. */
export default function BattleRoom({ battle, problem, update }) {
  const { you, opponent, question, work } = battle
  const { username } = useSession().user
  const [error, setError] = useState(null)
  const total = countTests(question)
  const hasSolved = bestOf(you) === total
  const { attempt, canRun, canSubmit, isChecking, secondsToWait, start } = useBattleCode(battle, hasSolved, update)
  const isRunning = attempt?.kind === 'run' && attempt.isWaiting
  const draftKey = draftKeyOfBattle(battle.id)

  useEffect(() => forgetOtherBattles(username, draftKey), [username, draftKey])

  async function giveUp() {
    if (!window.confirm(`Surrender? Then ${opponent.displayName} wins this battle.`)) return
    setError(null)
    try {
      update(await surrender(battle.id))
    } catch (reason) {
      setError(describeError(reason).message)
    }
  }

  return (
    <div className="room">
      <header className="room__head">
        <PlayerProgress name={you.displayName} rating={you.rating} passed={bestOf(you)} total={total} side="you" />
        <Clock battle={battle} />
        <PlayerProgress
          name={opponent.displayName}
          rating={opponent.rating}
          passed={bestOf(opponent)}
          total={total}
          side="rival"
        />
      </header>
      {(problem || error) && (
        <p className="room__problem" role="alert">
          {error ?? 'The connection is lost. We keep trying. Your code is safe in this browser, but the time goes on.'}
        </p>
      )}
      <p className={`room__news ${hasSolved ? '' : 'room__news--rival'}`} role="status">
        {describeLead({ hasSolved, isBehind: bestOf(opponent) === total, name: opponent.displayName, battle })}
      </p>
      <Workbench
        question={question}
        draftKey={draftKey}
        attempt={attempt}
        onSend={start}
        run={{ label: isRunning ? 'Running…' : 'Run', isBusy: !canRun }}
        submit={{
          label: describeSubmit({ hasSolved, canSubmit, isChecking, secondsToWait }),
          isBusy: !canSubmit,
          isOver: hasSolved,
        }}
        actions={
          <button className="button button--quiet room__surrender" type="button" onClick={giveUp}>
            Surrender
          </button>
        }
        note={!hasSolved && `${work.submissionsLeft} submissions left`}
        news={<BattleFeed battle={battle} total={total} />}
      />
    </div>
  )
}

/** The clock may stop early, so nobody should be surprised by that. */
function describeLead({ hasSolved, isBehind, name, battle: { clinchedAt } }) {
  if (hasSolved) {
    return clinchedAt
      ? `You have solved it! You win if ${name} finds no better solution before the clock stops.`
      : `You have solved it! ${name} can still find a better solution until the time is up.`
  }
  if (!isBehind) return null
  return clinchedAt
    ? `${name} has solved it. The clock now shows how long you can still win.`
    : `${name} has solved it, but you can still win with a better solution.`
}

function describeSubmit({ hasSolved, canSubmit, isChecking, secondsToWait }) {
  if (hasSolved) return 'Solved'
  if (canSubmit) return 'Submit'
  if (isChecking) return 'Checking…'
  return secondsToWait > 0 ? `Wait ${secondsToWait} s` : 'Sending…'
}

/** Draws itself every second, so that the rest of the page does not have to. */
function Clock({ battle }) {
  const seconds = useSecondsUntil(endOf(battle), battle.clockAhead)
  const isShort = seconds <= SHORT_SECONDS
  useTitle(formatClock(seconds))

  return (
    <div>
      {/* The key starts the pulse again every second */}
      <p key={isShort ? seconds : null} className={`room__clock ${isShort ? 'room__clock--short' : ''}`} role="timer">
        {formatClock(seconds)}
      </p>
      <p className="room__hint" role="status">
        {isShort && 'Last minute'}
      </p>
    </div>
  )
}
