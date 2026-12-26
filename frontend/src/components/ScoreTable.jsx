import './ScoreTable.css'

const PARTS = [
  { key: 'correctness', label: 'Correctness', most: 800 },
  { key: 'time', label: 'Time', most: 120 },
  { key: 'efficiency', label: 'Efficiency', most: 80 },
]

/** Where the points of both players come from. The bars start in the middle and grow outwards. */
export default function ScoreTable({ you, opponent, name }) {
  return (
    <table className="scores">
      <caption>Points</caption>
      <thead>
        <tr>
          <th scope="col">You</th>
          <td />
          <th scope="col">{name}</th>
        </tr>
      </thead>
      <tbody>
        {PARTS.map(({ key, label, most }) => (
          <tr key={key}>
            <Points value={you[key]} most={most} side="you" />
            <th scope="row">
              {label} <small>of {most}</small>
            </th>
            <Points value={opponent[key]} most={most} side="rival" />
          </tr>
        ))}
      </tbody>
    </table>
  )
}

function Points({ value, most, side }) {
  return (
    <td className={`scores__points scores__points--${side}`}>
      <div>
        <span className="scores__value">{value}</span>
        <span className="scores__bar">
          <span style={{ transform: `scaleX(${value / most})` }} />
        </span>
      </div>
    </td>
  )
}
