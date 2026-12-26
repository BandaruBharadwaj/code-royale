import { formatClock } from './time.js'
import './BattleFeed.css'

/** What both players have sent, the newest first. It never says more than the number of passed tests. */
export default function BattleFeed({ battle, total }) {
  const { you, opponent, startsAt } = battle
  const events = [
    ...you.attempts.map((attempt) => ({ ...attempt, side: 'you', name: 'You' })),
    ...opponent.attempts.map((attempt) => ({ ...attempt, side: 'rival', name: opponent.displayName })),
  ].sort((one, other) => Date.parse(other.receivedAt) - Date.parse(one.receivedAt))

  return (
    <section className="solve__news" aria-label="Feed">
      <h2>Feed</h2>
      {events.length === 0 && <p className="feed__empty">Nobody has submitted code yet.</p>}
      <ol className="feed" role="log">
        {events.map(({ side, name, receivedAt, checked, testsPassed }) => (
          <li key={side + receivedAt} className={`feed__event feed__event--${side}`}>
            <time>{formatClock((Date.parse(receivedAt) - Date.parse(startsAt)) / 1000)}</time>
            <span>
              {name} {describe({ checked, testsPassed, total })}
            </span>
          </li>
        ))}
      </ol>
    </section>
  )
}

function describe({ checked, testsPassed, total }) {
  if (!checked) return 'submitted code…'
  if (testsPassed === null) return 'submitted code, but the sandbox could not check it'
  return `passed ${testsPassed} of ${total} tests`
}
