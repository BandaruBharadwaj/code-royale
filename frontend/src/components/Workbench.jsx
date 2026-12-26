import { useEffect, useRef, useState } from 'react'

import { useSession } from '../session/session.js'
import CodeEditor from './CodeEditor.jsx'
import CompilerMessage from './CompilerMessage.jsx'
import Difficulty from './Difficulty.jsx'
import ExampleTest from './ExampleTest.jsx'
import { TOPICS } from './questionLabels.js'
import { forgetCode, loadCode, saveCode } from './savedCode.js'
import Statement from './Statement.jsx'
import TestTiles from './TestTiles.jsx'
import Verdict from './Verdict.jsx'
import { describeEffort, describeRun, describeSubmission } from './verdicts.js'
import './Workbench.css'

const VIEWS = { question: 'Question', code: 'Code', tests: 'Tests' }

/**
 * A question, the editor and the tests, for practice and for battles.
 * - draftKey: the name under which the code is saved in this browser
 * - attempt: what happened with the code, see useAttempt.js
 * - onSend: gets 'run' or 'submit' and the code
 * - run, submit: the buttons as { label, isBusy }, and isOver when nothing can be submitted any more
 * - above, actions, note, news: what a page adds above the question, to the buttons and beside the tests
 */
export default function Workbench({ question, draftKey, attempt, onSend, run, submit, ...added }) {
  const { above, actions, note, news } = added
  // Only small windows show one part at a time
  const [view, setView] = useState('question')
  const { username } = useSession().user
  const [saved, setSaved] = useState(() => loadCode(username, draftKey))
  const code = saved ?? question.starterCode

  function send(kind) {
    setView('tests')
    onSend(kind, code)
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
        {above}
        <h1>{question.title}</h1>
        <p className="solve__facts">
          <Difficulty level={question.difficulty} />
          <span>{TOPICS[question.topic]}</span>
        </p>
        <Statement text={question.statement} />
        <h2>Example</h2>
        <ExampleTest test={question.examples[0]} />
      </section>
      <Solution question={question} draftKey={draftKey} saved={saved} onSave={setSaved} />
      <div className="solve__actions">
        {actions}
        <div className="solve__notes">
          {note && <p>{note}</p>}
          <p>
            {!submit.isOver && (
              <>
                <kbd>Ctrl</kbd>+<kbd>Enter</kbd> submits.{' '}
              </>
            )}
            <kbd>Ctrl</kbd>+<kbd>M</kbd>, then <kbd>Tab</kbd> leaves the editor.
          </p>
        </div>
        {/* Not disabled while waiting, because a disabled button loses the keyboard focus */}
        <button className="button button--quiet" type="button" aria-disabled={run.isBusy} onClick={() => send('run')}>
          {run.label}
        </button>
        <button className="button" type="button" aria-disabled={submit.isBusy} onClick={() => send('submit')}>
          {submit.label}
        </button>
      </div>
      {news}
      <Tests question={question} attempt={attempt} isOld={isOld(attempt, code)} />
    </main>
  )
}

/** After a reload, nobody knows any more which code was sent. */
function isOld(attempt, code) {
  return Boolean(attempt && attempt.code !== undefined && attempt.code !== code)
}

function Tests({ question, attempt, isOld }) {
  const section = useRef(null)
  const { kind, result } = attempt ?? {}
  const outcomes = kind === 'run' ? result?.tests : undefined

  // A new result starts at the top
  useEffect(() => {
    section.current.scrollTop = 0
  }, [kind, result])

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

function describeAttempt({ kind, isWaiting, error, note, result }) {
  if (isWaiting) return note ?? (kind === 'run' ? 'Running your code…' : 'Checking your code with all tests…')
  if (error) return error
  return kind === 'run' ? describeRun(result) : describeSubmission(result)
}

function describeLook(attempt) {
  if (!attempt || attempt.isWaiting) return ''
  const isAccepted = (attempt.result?.verdict ?? attempt.result?.status) === 'ACCEPTED'
  return isAccepted ? 'solve__result--passed' : 'solve__result--failed'
}

function Solution({ question, draftKey, saved, onSave }) {
  const { username } = useSession().user
  const [isSafe, setIsSafe] = useState(true)
  // Counts how often someone started over, because every time needs a fresh editor
  const [round, setRound] = useState(0)

  function keep(code) {
    onSave(code)
    setIsSafe(saveCode(username, draftKey, code))
  }

  function startOver() {
    if (!window.confirm('Delete your code for this question and start over?')) return
    forgetCode(username, draftKey)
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
