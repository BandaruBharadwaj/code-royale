import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'

import { getReplay } from '../api/battles.js'
import Avatar from '../components/Avatar.jsx'
import { TITLES } from '../components/battleEnd.js'
import Difficulty from '../components/Difficulty.jsx'
import JavaCode from '../components/JavaCode.jsx'
import PageState from '../components/PageState.jsx'
import PointsChart from '../components/PointsChart.jsx'
import { countCodes, findMoments, readReplay } from '../components/replay.js'
import { formatClock } from '../components/time.js'
import { useLoaded } from '../components/useLoaded.js'
import { useTitle } from '../components/useTitle.js'
import { describeCode } from '../components/verdicts.js'
import './ReplayPage.css'

const PLAY_SECONDS = 20
const TICK_MS = 50

export default function ReplayPage() {
  const { id } = useParams()
  const { data: replay, error } = useLoaded(useCallback((signal) => getReplay(id, signal), [id]))
  useTitle(replay ? `Replay: ${replay.questionTitle}` : null)

  if (!replay) return <PageState error={error} title="No replay to show" />
  return <Replay key={id} replay={replay} />
}

function Replay({ replay }) {
  const battle = useMemo(() => readReplay(replay), [replay])
  const { second, isPlaying, play, stop, goTo } = usePlayback(battle.seconds)
  const names = { you: 'You', opponent: replay.opponent.displayName }

  return (
    <main className="replay wrap">
      <header>
        <h1>{replay.questionTitle}</h1>
        <p className="replay__facts">
          <Difficulty level={replay.difficulty} />
          <span>
            {TITLES[replay.outcome]} against {replay.opponent.displayName}, {replay.you.points} : {replay.opponent.points}
          </span>
        </p>
      </header>
      <PointsChart battle={battle} names={names} second={second} onSelect={goTo} />
      <Controls battle={battle} second={second} isPlaying={isPlaying} play={play} stop={stop} goTo={goTo} />
      <div className="replay__codes">
        <Side player={battle.you} name={names.you} second={second} side="you" />
        <Side player={battle.opponent} name={names.opponent} second={second} side="rival" />
      </div>
      <div className="replay__actions">
        <Link className="button button--quiet" to={`/battle/${replay.id}`}>
          Back to the result
        </Link>
        <Link className="button button--quiet" to={`/practice/${replay.question}`}>
          Practise this question
        </Link>
      </div>
    </main>
  )
}

/** The place in the battle, in seconds. It starts at the end, because that shows what both have written. */
function usePlayback(seconds) {
  const [second, setSecond] = useState(seconds)
  const [isPlaying, setIsPlaying] = useState(false)
  const isRunning = isPlaying && second < seconds

  useEffect(() => {
    if (!isRunning) return undefined
    let last = Date.now()
    const timer = setInterval(() => {
      const now = Date.now()
      const passed = ((now - last) / 1000 / PLAY_SECONDS) * seconds
      last = now
      setSecond((at) => Math.min(seconds, at + passed))
    }, TICK_MS)
    return () => clearInterval(timer)
  }, [isRunning, seconds])

  return {
    second,
    isPlaying: isRunning,
    play() {
      if (second >= seconds) setSecond(0)
      setIsPlaying(true)
    },
    stop() {
      setIsPlaying(false)
    },
    goTo(target) {
      setIsPlaying(false)
      setSecond(target)
    },
  }
}

function Controls({ battle, second, isPlaying, play, stop, goTo }) {
  const { seconds } = battle
  const moments = findMoments(battle)
  const before = moments.findLast((moment) => moment < second)
  const after = moments.find((moment) => moment > second)

  return (
    <div className="replay__controls" role="group" aria-label="Playback">
      <input
        type="range"
        min={0}
        max={seconds}
        step="any"
        value={second}
        aria-label="Time in the battle"
        aria-valuetext={formatClock(second)}
        onChange={(event) => goTo(Number(event.target.value))}
        onKeyDown={(event) => {
          const target = { ArrowLeft: before ?? 0, ArrowRight: after ?? seconds }[event.key]
          if (target === undefined) return
          event.preventDefault()
          goTo(target)
        }}
      />
      <div>
        <button className="button" type="button" onClick={isPlaying ? stop : play}>
          {isPlaying ? 'Pause' : 'Play'}
        </button>
        <button
          className="button button--quiet"
          type="button"
          aria-disabled={before === undefined}
          onClick={() => before !== undefined && goTo(before)}
        >
          Previous step
        </button>
        <button
          className="button button--quiet"
          type="button"
          aria-disabled={after === undefined}
          onClick={() => after !== undefined && goTo(after)}
        >
          Next step
        </button>
        <p>
          {formatClock(second)} <span>of {formatClock(seconds)}</span>
        </p>
      </div>
    </div>
  )
}

/** What one player had sent by then. */
function Side({ player, name, second, side }) {
  const box = useRef(null)
  const sent = countCodes(player, second)
  const code = player.codes[sent - 1]

  // Every code starts at its first line
  useEffect(() => {
    box.current.querySelector('pre')?.scrollTo?.(0, 0)
  }, [sent])

  return (
    <section className={`replay__side replay__side--${side}`} aria-label={name} ref={box}>
      <div className="replay__player">
        <Avatar avatarKey={player.avatarKey} size="small" />
        <div>
          <h2>{name}</h2>
          <p>{describeSent(player, sent)}</p>
        </div>
        <p className="replay__points">{code?.points ?? 0}</p>
      </div>
      {code && (
        <>
          <p className="replay__verdict" data-solved={code.status === 'ACCEPTED'}>
            Sent at {formatClock(code.second)}: {describeCode(code)}
            {code.before !== null && <span>New lines are green.</span>}
          </p>
          <JavaCode code={code.sourceCode} before={code.before} label={`Code of ${name}`} />
        </>
      )}
    </section>
  )
}

function describeSent({ codes }, sent) {
  if (codes.length === 0) return 'Sent no code in this battle'
  return sent === 0 ? 'Has not sent any code yet' : `Code ${sent} of ${codes.length}`
}
