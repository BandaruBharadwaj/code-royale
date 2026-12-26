import { count } from './progressLabels.js'

const TIME = new Intl.DateTimeFormat(undefined, { hour: 'numeric', minute: '2-digit' })

/** Days in a row with a solved question, and until when today counts. */
export default function Streak({ streak: { days, countedToday, dayEndsAt } }) {
  const until = TIME.format(new Date(dayEndsAt))
  return (
    <>
      <dt>Daily streak</dt>
      <dd>{count(days, 'day')}</dd>
      <dd className="collected__hint">{describe(days, countedToday, until)}</dd>
    </>
  )
}

function describe(days, countedToday, until) {
  if (countedToday) return `Today counts. The next day begins at ${until}.`
  return days > 0 ? `Solve a question before ${until} to keep it.` : `Solve a question before ${until} to start one.`
}
