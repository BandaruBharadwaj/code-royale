import './PlayerProgress.css'

/** How many tests a player has passed. Your bar is blue, and both bars grow towards the clock. */
export default function PlayerProgress({ name, rating, passed, total, side }) {
  return (
    <div className={`progress progress--${side}`}>
      <p className="progress__name">
        {name} <span className="progress__rating">{rating}</span>
      </p>
      <div
        className="progress__bar"
        role="progressbar"
        aria-label={`Tests passed by ${name}`}
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={passed}
      >
        <span style={{ transform: `scaleX(${passed / total})` }} />
      </div>
      <p className="progress__count">
        {passed}/{total} tests
      </p>
    </div>
  )
}
