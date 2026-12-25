import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, useParams } from 'react-router'

import { getQuestion } from '../api/questions.js'
import CodeEditor from '../components/CodeEditor.jsx'
import CompilerMessage from '../components/CompilerMessage.jsx'
import Difficulty from '../components/Difficulty.jsx'
import ExampleTest from '../components/ExampleTest.jsx'
import PageState from '../components/PageState.jsx'
import Statement from '../components/Statement.jsx'
import TestTiles from '../components/TestTiles.jsx'
import Verdict from '../components/Verdict.jsx'
import { TOPICS } from '../components/questionLabels.js'
import { forgetCode, loadCode, saveCode } from '../components/savedCode.js'
import { useAttempt } from '../components/useAttempt.js'
import { useLoaded } from '../components/useLoaded.js'
import { describeEffort, describeRun, describeSubmission } from '../components/verdicts.js'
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
  const { username } = useSession().user
  const [saved, setSaved] = useState(() => loadCode(username, question.slug))
  const code = saved ?? question.starterCode
  const { attempt, start } = useAttempt(question.slug)
  const isWaiting = attempt?.isWaiting ?? false

  function send(kind) {
    setView('tests')
    start(kind, code)
  }

  function submitWithKeyboard(event) {
    if (event.key !== 'Enter' || !(event.ctrlKey || event.metaKey)) return
    // The editor would add a line
    event.preventDefault()
    event.stopPropagation()
    if (!event.repeat) send('submit')
  }

  return (
    <main className="solve" data-view={view} onKeyDownCapture={submitWithKeyboard}>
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
      <Solution question={question} saved={saved} onSave={setSaved} />
      <div className="solve__actions">
        <p className="solve__keys">
          In the editor, Tab indents your code. To leave with the keyboard, press <kbd>Ctrl</kbd>+<kbd>M</kbd> and then{' '}
          <kbd>Tab</kbd>. <kbd>Ctrl</kbd>+<kbd>Enter</kbd> submits.
        </p>
        {/* Not disabled while waiting, because a disabled button loses the keyboard focus */}
        <button className="button button--quiet" type="button" aria-disabled={isWaiting} onClick={() => send('run')}>
          {isWaiting && attempt.kind === 'run' ? 'Running…' : 'Run'}
        </button>
        <button className="button" type="button" aria-disabled={isWaiting} onClick={() => send('submit')}>
          {isWaiting && attempt.kind === 'submit' ? 'Checking…' : 'Submit'}
        </button>
      </div>
      <Tests question={question} attempt={attempt} isOld={attempt !== null && attempt.code !== code} />
    </main>
  )
}

function Tests({ question, attempt, isOld }) {
  const section = useRef(null)
  const { kind, result } = attempt ?? {}
  const outcomes = kind === 'run' ? result?.tests : undefined

  // A new result starts at the top
  useEffect(() => {
    section.current.scrollTop = 0
  }, [attempt])

  return (
    <section className="solve__tests" aria-label="Tests" ref={section}>
      <h2>Tests</h2>
      <div className={`solve__result ${describeLook(attempt)}`} role="status">
        {attempt && <p>{describeAttempt(attempt)}</p>}
        {result?.status === 'ACCEPTED' && <p>{describeEffort(result)}</p>}
        {isOld && !attempt.isWaiting && <p>Your code has changed since then.</p>}
      </div>
      {result?.compilerMessage && <CompilerMessage>{result.compilerMessage}</CompilerMessage>}
      {kind === 'submit' && result?.tests.length > 0 && !result.compilerMessage && (
        <TestTiles key={result.id} tests={result.tests} />
      )}
      <ol className="solve__examples">
        {question.examples.map((test, index) => (
          <li key={index}>
            <h3>
              Test {index + 1} {outcomes && <Verdict of={outcomes[index].verdict} />}
            </h3>
            <ExampleTest test={test} outcome={outcomes?.[index]} />
          </li>
        ))}
      </ol>
      <p>
        {question.hiddenTests} more {question.hiddenTests === 1 ? 'test is' : 'tests are'} hidden, so that only real
        solutions pass.
      </p>
    </section>
  )
}

function describeAttempt({ kind, isWaiting, error, result }) {
  if (isWaiting) return kind === 'run' ? 'Running your code…' : 'Checking your code with all tests…'
  if (error) return error
  return kind === 'run' ? describeRun(result) : describeSubmission(result)
}

function describeLook(attempt) {
  if (!attempt || attempt.isWaiting) return ''
  const isAccepted = (attempt.result?.verdict ?? attempt.result?.status) === 'ACCEPTED'
  return isAccepted ? 'solve__result--passed' : 'solve__result--failed'
}

function Solution({ question, saved, onSave }) {
  const { username } = useSession().user
  const [isSafe, setIsSafe] = useState(true)
  // Counts how often someone started over, because every time needs a fresh editor
  const [round, setRound] = useState(0)

  function keep(code) {
    onSave(code)
    setIsSafe(saveCode(username, question.slug, code))
  }

  function startOver() {
    if (!window.confirm('Delete your code for this question and start over?')) return
    forgetCode(username, question.slug)
    onSave(null)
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
    </section>
  )
}
