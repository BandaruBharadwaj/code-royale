import { useEffect, useRef } from 'react'
import { Link } from 'react-router'

import { useSession } from '../session/session.js'
import { bestOf, countTests, describeResult } from './battleEnd.js'
import { draftKeyOfBattle, loadCode, saveCode } from './savedCode.js'
import { useTitle } from './useTitle.js'
import Versus from './Versus.jsx'
import './Meeting.css'

/** The battle after the time is over. Scores, winner and rating follow in the next phase. */
export default function BattleOver({ battle, problem }) {
  const { status, you, opponent, question } = battle
  const { username } = useSession().user
  const { title, text } = describeResult(battle)
  const isChecking = status === 'EVALUATING'
  const heading = useRef(null)
  const total = countTests(question)
  useTitle(title)

  // The editor is gone, so the keyboard needs a new place
  useEffect(() => heading.current.focus(), [])

  /** The code from the battle is a good start for practice, if there is nothing yet. */
  function keepCode() {
    const code = loadCode(username, draftKeyOfBattle(battle.id))
    if (code !== null && loadCode(username, question.slug) === null) saveCode(username, question.slug, code)
  }

  return (
    <main className="meeting wrap">
      <div>
        <h1 ref={heading} tabIndex={-1}>
          {title}
        </h1>
        <p className="meeting__text" role="status">
          {isChecking ? 'The last code is still being checked…' : text}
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
        <p className="versus__clock">vs</p>
      </Versus>
      {!isChecking && (
        <div className="meeting__actions">
          <Link className="button" to="/arena">
            Back to the arena
          </Link>
          <Link className="button button--quiet" to={`/practice/${question.slug}`} onClick={keepCode}>
            Practise this question
          </Link>
        </div>
      )}
    </main>
  )
}
