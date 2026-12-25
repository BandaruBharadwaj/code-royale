import { DIFFICULTIES } from './questionLabels.js'
import './Difficulty.css'

/** One to three bars. Not green or red, because those mean passed and failed. */
export default function Difficulty({ level }) {
  const bars = Object.keys(DIFFICULTIES).indexOf(level) + 1

  return (
    <span className="difficulty">
      <span className="difficulty__bars" aria-hidden="true">
        {[1, 2, 3].map((bar) => (
          <span key={bar} data-filled={bar <= bars} />
        ))}
      </span>
      {DIFFICULTIES[level]}
    </span>
  )
}
