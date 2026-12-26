import Difficulty from './Difficulty.jsx'
import { useSecondsUntil } from './time.js'
import { useTitle } from './useTitle.js'
import Versus from './Versus.jsx'
import './Meeting.css'

/** The last seconds before both players see the question. */
export default function Countdown({ battle }) {
  const seconds = useSecondsUntil(battle.startsAt, battle.clockAhead)
  useTitle('Get ready!')

  return (
    <main className="meeting wrap">
      <div role="status">
        <h1>Get ready</h1>
      </div>
      <p className="meeting__facts">
        <Difficulty level={battle.difficulty} />
      </p>
      <Versus you={battle.you} opponent={battle.opponent}>
        <p className="versus__clock versus__clock--start" role="timer" key={seconds}>
          {seconds}
        </p>
      </Versus>
    </main>
  )
}
