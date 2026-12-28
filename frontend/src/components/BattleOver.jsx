import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { askForRematch } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import { useProgress } from '../progress/progress.js'
import { useSession } from '../session/session.js'
import { bestOf, countTests, describeResult } from './battleEnd.js'
import GuestHint from './GuestHint.jsx'
import NewRank from './NewRank.jsx'
import Rewards from './Rewards.jsx'
import { draftKeyOfBattle, loadCode, saveCode } from './savedCode.js'
import ScoreTable from './ScoreTable.jsx'
import { useTitle } from './useTitle.js'
import Versus from './Versus.jsx'
import './BattleOver.css'
import './Meeting.css'

/** The battle after playing has stopped: who won, why, and what it changed. */
export default function BattleOver({ battle, problem }) {
  const { status, you, opponent, question, result } = battle
  const { username } = useSession().user
  const { title, text } = describeResult(battle)
  const heading = useRef(null)
  const total = countTests(question)
  const { refresh } = useProgress()
  const hasResult = Boolean(result)
  const isPractice = battle.matchType === 'COMPUTER'
  useTitle(title)

  // The editor is gone, so the keyboard needs a new place
  useEffect(() => heading.current.focus(), [])

  useEffect(() => {
    if (hasResult) refresh()
  }, [hasResult, refresh])

  /** The code from the battle is a good start for practice, if there is nothing yet. */
  function keepCode() {
    const code = loadCode(username, draftKeyOfBattle(battle.id))
    if (code !== null && loadCode(username, question.slug) === null) saveCode(username, question.slug, code)
  }

  return (
    <main className="meeting wrap">
      <div>
        <h1 ref={heading} tabIndex={-1} className={result?.outcome === 'WIN' ? 'battle-over--won' : undefined}>
          {title}
        </h1>
        <p className="meeting__text" role="status">
          {text}
        </p>
      </div>
      {problem && (
        <p className="form-error" role="alert">
          {problem}
        </p>
      )}
      <Versus
        you={you}
        opponent={opponent}
        notes={[you, opponent].map((player) => `${bestOf(player)} of ${total} tests passed`)}
      >
        <p className="versus__clock battle-over__score">
          {result ? `${result.you.total} : ${result.opponent.total}` : 'vs'}
        </p>
      </Versus>
      {result && (
        <>
          <ScoreTable you={result.you} opponent={result.opponent} name={opponent.displayName} />
          <Rewards result={result} name={opponent.displayName} isPractice={isPractice} />
          <NewRank />
          <GuestHint />
        </>
      )}
      {status !== 'EVALUATING' && (
        <>
          <Rematch battle={battle} />
          <div className="meeting__actions">
            {result && (
              <Link className="button button--quiet" to={`/battle/${battle.id}/replay`}>
                Watch the replay
              </Link>
            )}
            <Link className="button button--quiet" to="/battle/find">
              Next match
            </Link>
            <Link className="button button--quiet" to={`/practice/${question.slug}`} onClick={keepCode}>
              Practise this question
            </Link>
            <Link className="button button--quiet" to="/arena">
              Back to the arena
            </Link>
          </div>
        </>
      )}
    </main>
  )
}

/**
 * Whoever clicks first waits in a new lobby, and the other one joins with the same button. The computer never
 * needs a lobby.
 */
function Rematch({ battle: { id, opponent, rematchOffered } }) {
  const navigate = useNavigate()
  const [isSending, setIsSending] = useState(false)
  const [error, setError] = useState(null)

  async function meetAgain() {
    if (isSending) return
    setIsSending(true)
    setError(null)
    try {
      const next = await askForRematch(id)
      navigate(next.inviteCode ? `/battle/lobby/${next.inviteCode}` : `/battle/${next.id}`)
    } catch (reason) {
      setError(describeError(reason).message)
      setIsSending(false)
    }
  }

  return (
    <div>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="meeting__actions">
        <button className="button" type="button" aria-disabled={isSending} onClick={meetAgain}>
          {rematchOffered ? 'Accept the rematch' : 'Rematch'}
        </button>
        <p role="status">{rematchOffered && `${opponent.displayName} wants to play again.`}</p>
      </div>
    </div>
  )
}
