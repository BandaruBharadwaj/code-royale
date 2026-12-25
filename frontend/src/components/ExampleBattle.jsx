import { useEffect, useState } from 'react'

import { battleAt, END_SECOND, FINAL_SCORE, TESTS } from './exampleBattle.js'
import { formatClock } from './time.js'
import './ExampleBattle.css'

const PLAY_SECONDS = 14
const TICK_MS = 100

const CODE = `class Solution {
  int[] twoSum(int[] a, int target) {
    var seen = new HashMap<Integer, Integer>();
    for (int i = 0; i < a.length; i++) {
      Integer j = seen.get(target - a[i]);
      if (j != null) return new int[] { j, i };
      seen.put(a[i], i);
    }
    return new int[0];
  }
}`

const prefersReducedMotion = () =>
  window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false

export default function ExampleBattle() {
  const [second, setSecond] = useState(() => (prefersReducedMotion() ? END_SECOND : 0))
  const battle = battleAt(second)
  const { finished } = battle

  useEffect(() => {
    if (finished) return undefined
    const step = (END_SECOND / PLAY_SECONDS) * (TICK_MS / 1000)
    const timer = setInterval(() => setSecond((now) => now + step), TICK_MS)
    return () => clearInterval(timer)
  }, [finished])

  return (
    <figure className="battle">
      <div className="battle__frame">
        <div className="battle__screen">
          <div className="battle__head">
            <Player name="Asha" rating={1084} passed={battle.asha} side="you" />
            <p className="battle__clock">{formatClock(battle.secondsLeft)}</p>
            <Player name="Ben" rating={1102} passed={battle.ben} side="rival" />
          </div>

          <div className="battle__body">
            <pre className="battle__code" aria-label="Asha's solution">
              <code>{CODE.slice(0, Math.round(CODE.length * battle.progress))}</code>
              {!finished && <span className="battle__caret" aria-hidden="true" />}
            </pre>

            <ol className="battle__feed">
              {battle.feed.map((event) => (
                <li key={event.at} className={`battle__event battle__event--${event.player}`}>
                  <time>{formatClock(event.at)}</time>
                  {event.text}
                </li>
              ))}
            </ol>
          </div>

          <div className={`battle__result ${finished ? 'battle__result--shown' : ''}`}>
            {finished && (
              <>
                <strong>Asha wins</strong>
                <span className="battle__score">
                  {FINAL_SCORE.asha} : {FINAL_SCORE.ben}
                </span>
                <button type="button" className="button button--quiet" onClick={() => setSecond(0)}>
                  Replay
                </button>
              </>
            )}
          </div>
        </div>
      </div>
      <figcaption>An example battle, played at high speed.</figcaption>
    </figure>
  )
}

function Player({ name, rating, passed, side }) {
  return (
    <div className={`player player--${side}`}>
      <p className="player__name">
        {name} <span className="player__rating">{rating}</span>
      </p>
      <div
        className="player__bar"
        role="progressbar"
        aria-label={`Tests passed by ${name}`}
        aria-valuemin={0}
        aria-valuemax={TESTS}
        aria-valuenow={passed}
      >
        <span style={{ transform: `scaleX(${passed / TESTS})` }} />
      </div>
      <p className="player__count">
        {passed}/{TESTS} tests
      </p>
    </div>
  )
}
