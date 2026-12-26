import { Link, useSearchParams } from 'react-router'

import { listSolved } from '../api/practice.js'
import { listQuestions } from '../api/questions.js'
import Difficulty from '../components/Difficulty.jsx'
import Field from '../components/Field.jsx'
import PageState from '../components/PageState.jsx'
import { DIFFICULTIES, TOPICS } from '../components/questionLabels.js'
import { useLoaded } from '../components/useLoaded.js'
import './PracticePage.css'

export default function PracticePage() {
  const { data: questions, error } = useLoaded(listQuestions)
  // Without an answer, the list only has no marks
  const { data: solved = [] } = useLoaded(listSolved)
  // In the address, so that going back from a question keeps the choice
  const [filter, setFilter] = useSearchParams()
  const difficulty = filter.get('difficulty') ?? ''
  const topic = filter.get('topic') ?? ''

  if (!questions) return <PageState error={error} title="No questions to show" />

  const topicsInUse = Object.entries(TOPICS).filter(([key]) => questions.some((one) => one.topic === key))
  const shown = questions.filter(
    (one) => (!difficulty || one.difficulty === difficulty) && (!topic || one.topic === topic),
  )

  function choose(event) {
    const { name, value } = event.target
    setFilter(
      (before) => {
        if (value) before.set(name, value)
        else before.delete(name)
        return before
      },
      { replace: true },
    )
  }

  return (
    <main className="practice wrap">
      <h1>Practice arena</h1>
      <p className="practice__intro">Just you and the question. No clock, no opponent, as many tries as you like. Your first
        solution of each question brings XP.</p>
      <div className="practice__filter">
        <Field as="select" label="Difficulty" name="difficulty" value={difficulty} onChange={choose}>
          <option value="">All</option>
          {Object.entries(DIFFICULTIES).map(([key, label]) => (
            <option key={key} value={key}>
              {label}
            </option>
          ))}
        </Field>
        <Field as="select" label="Topic" name="topic" value={topic} onChange={choose}>
          <option value="">All</option>
          {topicsInUse.map(([key, label]) => (
            <option key={key} value={key}>
              {label}
            </option>
          ))}
        </Field>
        <p role="status">{shown.length === 1 ? '1 question' : `${shown.length} questions`}</p>
      </div>
      {shown.length === 0 ? (
        <p>
          No question fits this choice.{' '}
          <button className="button button--quiet" type="button" onClick={() => setFilter({}, { replace: true })}>
            Show all
          </button>
        </p>
      ) : (
        <ul className="practice__list">
          {shown.map((question) => (
            <li key={question.slug}>
              <Link to={`/practice/${question.slug}`}>
                <strong>{question.title}</strong>
                <span className="practice__facts">
                  <Difficulty level={question.difficulty} />
                  <span>{TOPICS[question.topic]}</span>
                  {solved.includes(question.slug) && <span className="practice__solved">✓ Solved</span>}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </main>
  )
}
