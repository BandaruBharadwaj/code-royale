import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'

import { createChallenge, getSearch, startAgainstComputer, stopSearch } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import { describeEnd } from '../components/battleEnd.js'
import Difficulty from '../components/Difficulty.jsx'
import Meeting from '../components/Meeting.jsx'
import PageState from '../components/PageState.jsx'
import StartBattle from '../components/StartBattle.jsx'
import { formatClock, useServerTime } from '../components/time.js'
import { usePolled } from '../components/usePolled.js'
import './FindMatchPage.css'

const ASK_EVERY_MS = 1000

/** After this time, the page suggests something else to do. */
const LONG_WAIT_SECONDS = 20

export default function FindMatchPage() {
  const [battleId, setBattleId] = useState(null)

  if (!battleId) return <Search onFound={setBattleId} />
  return (
    <Meeting
      key={battleId}
      battleId={battleId}
      renderEnd={(battle) =>
        isBackInLine(battle) && (
          <Search notice={`${describeEnd(battle)} You keep your place in the line.`} onFound={setBattleId} />
        )
      }
    />
  )
}

/** The server puts players back into the line if only the opponent was missing. */
function isBackInLine({ matchType, you, opponent }) {
  if (matchType !== 'RANDOM' || you.state === 'LEFT') return false
  return opponent.state === 'LEFT' || (you.state === 'READY' && opponent.state !== 'READY')
}

/** Shows the form, or how the search is going if this player is looking for an opponent already. */
function Search({ notice, onFound }) {
  const { data: search, error, problem, update } = usePolled(getSearch, ASK_EVERY_MS)
  const isWaiting = search?.state === 'WAITING'
  const message = error ?? problem
  useStopWhenLeaving(isWaiting)

  useEffect(() => {
    if (search?.battleId) onFound(search.battleId)
  }, [search, onFound])

  if (search?.battleId || (!search && !message)) return <PageState />
  return (
    <main className="find wrap">
      {message && (
        <p className="form-error" role="alert">
          {message}
        </p>
      )}
      {isWaiting ? (
        <Waiting search={search} notice={notice} update={update} />
      ) : (
        <>
          <h1>Find a match</h1>
          <StartBattle onSearch={update} />
        </>
      )}
    </main>
  )
}

/** Whoever goes to another page no longer waits. After closing the browser, the server notices by itself. */
function useStopWhenLeaving(isWaiting) {
  const waiting = useRef(false)

  useEffect(() => {
    waiting.current = isWaiting
  }, [isWaiting])

  useEffect(
    () => () => {
      if (waiting.current) stopSearch().catch(() => {})
    },
    [],
  )
}

function Waiting({ search, notice, update }) {
  const navigate = useNavigate()
  const [error, setError] = useState(null)
  const [sending, setSending] = useState(false)
  const now = useServerTime(search.clockAhead)
  // While the server creates the battle, it does not send any details
  const { difficulty, since } = search
  const seconds = since ? Math.max(0, Math.floor((now - Date.parse(since)) / 1000)) : null

  async function run(action) {
    if (sending) return
    setSending(true)
    setError(null)
    try {
      await action()
    } catch (reason) {
      setError(describeError(reason).message)
      setSending(false)
    }
  }

  async function stop() {
    await stopSearch()
    update(await getSearch())
  }

  async function challenge() {
    const lobby = await createChallenge(difficulty)
    navigate(`/battle/lobby/${lobby.inviteCode}`)
  }

  async function playComputer() {
    const battle = await startAgainstComputer(difficulty)
    navigate(`/battle/${battle.id}`)
  }

  return (
    <>
      <h1>Looking for an opponent</h1>
      {notice && <p role="status">{notice}</p>}
      <div className="find__search">
        <span className="find__scan" aria-hidden="true" />
        {since ? (
          <>
            <p className="find__clock" role="timer">
              {formatClock(seconds)}
            </p>
            <p>
              <Difficulty level={difficulty} />
            </p>
            <p>
              Rating {search.ratingFrom} to {search.ratingTo}. The range grows while you wait, up to 500
              points each way.
            </p>
          </>
        ) : (
          <p>Almost there…</p>
        )}
      </div>
      {seconds >= LONG_WAIT_SECONDS && (
        <div className="find__long" role="status">
          <p>Nobody else seems to be looking right now. You can keep waiting, or play the computer at once.</p>
          <button
            className="button"
            type="button"
            aria-disabled={sending}
            onClick={() => run(playComputer)}
          >
            Play the computer
          </button>
          <button
            className="button button--quiet"
            type="button"
            aria-disabled={sending}
            onClick={() => run(challenge)}
          >
            Challenge a friend
          </button>
        </div>
      )}
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="find__stop">
        <button className="button button--quiet" type="button" aria-disabled={sending} onClick={() => run(stop)}>
          Stop searching
        </button>
        <p>Keep this page open. Leaving it ends the search.</p>
      </div>
    </>
  )
}
