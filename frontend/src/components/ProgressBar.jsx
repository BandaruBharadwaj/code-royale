import './ProgressBar.css'

/** How much of a goal is reached. The text next to it should say the same in words. */
export default function ProgressBar({ label, value, max, isDone = value >= max }) {
  return (
    <div
      className="goal-bar"
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={max}
      aria-valuenow={value}
      data-done={isDone}
    >
      <span style={{ transform: `scaleX(${value / max})` }} />
    </div>
  )
}
