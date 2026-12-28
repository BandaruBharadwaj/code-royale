import { formatClock } from './time.js'
import { drawPoints, percent } from './replay.js'
import { describeCode } from './verdicts.js'
import './PointsChart.css'

const SIDES = ['you', 'opponent']

/**
 * The points of both players over the time of the battle. Everything after `second` is still pale. A click on a
 * mark goes to its moment.
 */
export default function PointsChart({ battle, names, second, onSelect }) {
  const { seconds } = battle
  const now = percent(second, seconds)

  return (
    <figure className="points-chart">
      <figcaption>
        <strong>Points</strong>
        {SIDES.map((side) => (
          <span key={side} className={`points-chart__key points-chart__key--${side}`}>
            {names[side]}
          </span>
        ))}
      </figcaption>
      <div className="points-chart__plot">
        {[1000, 0].map((points) => (
          <span key={points} className="points-chart__tick" style={{ top: `${100 - points / 10}%` }} aria-hidden="true">
            {points.toLocaleString('en')}
          </span>
        ))}
        <span className="points-chart__limit" aria-hidden="true">
          <span>800, all tests passed</span>
        </span>
        <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
          {SIDES.toReversed().map((side) => (
            <path key={side} className={`points-chart__line--${side} points-chart__line--later`} d={drawPoints(battle[side], seconds)} />
          ))}
          <g style={{ clipPath: `inset(-5% ${100 - now}% -5% 0)` }}>
            {/* Without anything in it, a group would have no size */}
            <rect width="100" height="100" fill="none" />
            {SIDES.toReversed().map((side) => (
              <path key={side} className={`points-chart__line--${side}`} d={drawPoints(battle[side], seconds)} />
            ))}
          </g>
        </svg>
        <span className="points-chart__now" style={{ left: `${now}%` }} aria-hidden="true" />
        {SIDES.flatMap((side) =>
          battle[side].codes.map((code, index) => {
            const text = `${formatClock(code.second)}, ${names[side]}: ${describeCode(code)}, ${code.points} points`
            return (
              <button
                key={side + index}
                type="button"
                className={`points-chart__mark points-chart__mark--${side}`}
                style={{ left: `${percent(code.second, seconds)}%`, top: `${100 - code.points / 10}%` }}
                data-later={code.second > second}
                data-edge={edgeOf(percent(code.second, seconds))}
                data-text={text}
                aria-label={text}
                onClick={() => onSelect(code.second)}
              />
            )
          }),
        )}
      </div>
    </figure>
  )
}

/** Next to the edge, the text of a mark opens towards the middle. */
function edgeOf(position) {
  if (position < 25) return 'start'
  return position > 75 ? 'end' : undefined
}
