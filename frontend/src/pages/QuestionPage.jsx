import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router'

import { getQuestion } from '../api/questions.js'
import CodeEditor from '../components/CodeEditor.jsx'
import Difficulty from '../components/Difficulty.jsx'
import ExampleTest from '../components/ExampleTest.jsx'
import PageState from '../components/PageState.jsx'
import Statement from '../components/Statement.jsx'
import { TOPICS } from '../components/questionLabels.js'
import { forgetCode, loadCode, saveCode } from '../components/savedCode.js'
import { useLoaded } from '../components/useLoaded.js'
import { useSession } from '../session/session.js'
import './QuestionPage.css'

const VIEWS = { question: 'Question', code: 'Code', tests: 'Tests' }

export default function QuestionPage() {
  const { slug } = useParams()
  const { data: question, error } = useLoaded(useCallback((signal) => getQuestion(slug, signal), [slug]))

  if (!question) return <PageState error={error} title="No question to show" />
  return <Question key={question.slug} question={question} />
}

function Question({ question }) {
  // Only small windows show one part at a time
  const [view, setView] = useState('question')

  return (
    <main className="solve" data-view={view}>
      <div className="solve__switch" role="group" aria-label="Part of the page">
        {Object.entries(VIEWS).map(([key, label]) => (
          <button key={key} type="button" aria-pressed={view === key} onClick={() => setView(key)}>
            {label}
          </button>
        ))}
      </div>
      <section className="solve__question" aria-label="Question">
        <Link to="/practice">All questions</Link>
        <h1>{question.title}</h1>
        <p className="solve__facts">
          <Difficulty level={question.difficulty} />
          <span>{TOPICS[question.topic]}</span>
        </p>
        <Statement text={question.statement} />
        <h2>Example</h2>
        <ExampleTest test={question.examples[0]} />
      </section>
      <Solution question={question} />
      <section className="solve__tests" aria-label="Tests">
        <h2>Tests</h2>
        <ol>
          {question.examples.map((test, index) => (
            <li key={index}>
              <h3>Test {index + 1}</h3>
              <ExampleTest test={test} />
            </li>
          ))}
        </ol>
        <p>
          {question.hiddenTests} more {question.hiddenTests === 1 ? 'test is' : 'tests are'} hidden, so that only real
          solutions pass.
        </p>
        <p>You cannot run your code yet. That comes with the next version of Code Royale.</p>
      </section>
    </main>
  )
}

function Solution({ question }) {
  const { username } = useSession().user
  const [saved, setSaved] = useState(() => loadCode(username, question.slug))
  const [isSafe, setIsSafe] = useState(true)
  // Counts how often someone started over, because every time needs a fresh editor
  const [round, setRound] = useState(0)

  function keep(code) {
    setSaved(code)
    setIsSafe(saveCode(username, question.slug, code))
  }

  function startOver() {
    if (!window.confirm('Delete your code for this question and start over?')) return
    forgetCode(username, question.slug)
    setSaved(null)
    setIsSafe(true)
    setRound(round + 1)
  }

  return (
    <section className="solve__code" aria-label="Your solution">
      <div className="solve__file">
        <h2>Solution.java</h2>
        {saved !== null && (
          <>
            <p>{isSafe ? 'Saved in this browser' : 'Not saved: this browser does not allow it'}</p>
            <button className="button button--quiet" type="button" onClick={startOver}>
              Start over
            </button>
          </>
        )}
      </div>
      <p className="solve__phone">The editor is made for a real keyboard. On a phone, some things may not work.</p>
      <CodeEditor
        key={round}
        label="Your solution"
        initialValue={saved ?? question.starterCode}
        onChange={keep}
      />
      <p className="solve__keys">
        In the editor, Tab indents your code. To leave with the keyboard, press <kbd>Ctrl</kbd>+<kbd>M</kbd> and then{' '}
        <kbd>Tab</kbd>.
      </p>
    </section>
  )
}
