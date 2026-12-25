import { useEffect, useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'

import {
  archiveQuestion,
  changeQuestion,
  checkSolution,
  createQuestion,
  publishQuestion,
} from '../api/adminQuestions.js'
import { describeError } from '../api/errors.js'
import CodeEditor from './CodeEditor.jsx'
import CompilerMessage from './CompilerMessage.jsx'
import { OutcomeRows } from './ExampleTest.jsx'
import Field from './Field.jsx'
import { DIFFICULTIES, STATUSES, TOPICS, VALUE_TYPES } from './questionLabels.js'
import Statement from './Statement.jsx'
import { useForm } from './useForm.js'
import Verdict from './Verdict.jsx'
import { VERDICTS } from './verdicts.js'
import './QuestionForm.css'

const EMPTY = {
  slug: '',
  title: '',
  statement: '',
  difficulty: 'EASY',
  topic: 'ARRAYS',
  methodName: '',
  returnType: 'int',
  parameters: [{ name: '', type: 'int' }],
  battleMinutes: 15,
  timeLimitMs: 2000,
  referenceSolution: 'import java.util.*;\n\nclass Solution {\n\n}\n',
  tests: [
    { hidden: false, arguments: '', expected: '' },
    { hidden: true, arguments: '', expected: '' },
  ],
}

/** Writes a new question, or changes one that players cannot see at the moment. */
export default function QuestionForm({ question: loaded = null }) {
  const navigate = useNavigate()
  const [question, setQuestion] = useState(loaded)
  const [draft, setDraft] = useState(loaded?.content ?? EMPTY)
  const [isChanged, setIsChanged] = useState(false)
  const [notice, setNotice] = useState(useLocation().state?.notice ?? null)
  const [statusError, setStatusError] = useState(null)
  // What our solution did when it last ran, and whether it is running right now
  const [check, setCheck] = useState(null)
  const [isChecking, setIsChecking] = useState(false)
  const isPublished = question?.status === 'PUBLISHED'

  const { errors, sending, onSubmit } = useForm(async () => {
    setNotice(null)
    setStatusError(null)
    const content = {
      ...draft,
      battleMinutes: Number(draft.battleMinutes),
      timeLimitMs: Number(draft.timeLimitMs),
    }
    if (question) {
      setCheck(null)
      setQuestion(await changeQuestion(question.id, content))
      setIsChanged(false)
      setNotice('Saved')
    } else {
      const { id } = await createQuestion(content)
      navigate(`/admin/questions/${id}`, { replace: true, state: { notice: 'Saved as a draft' } })
    }
  })
  const hasFieldErrors = Object.keys(errors.fields).length > 0

  // The browser asks before it closes a page with unsaved work
  useEffect(() => {
    if (!isChanged) return undefined
    const ask = (event) => event.preventDefault()
    window.addEventListener('beforeunload', ask)
    return () => window.removeEventListener('beforeunload', ask)
  }, [isChanged])

  function change(changes) {
    setDraft((before) => ({ ...before, ...changes }))
    setIsChanged(true)
    setNotice(null)
  }

  const input = (name) => ({
    name,
    value: draft[name],
    error: errors.fields[name],
    onChange: (event) => change({ [name]: event.target.value }),
  })

  async function changeStatus(send, message) {
    setNotice(null)
    setStatusError(null)
    try {
      setQuestion(await send(question.id))
      setNotice(message)
    } catch (error) {
      setStatusError(describeError(error).message)
    }
  }

  async function runCheck() {
    if (isChecking) return
    setNotice(null)
    setStatusError(null)
    setCheck(null)
    setIsChecking(true)
    try {
      const result = await checkSolution(question.id)
      setCheck(result)
      if (result.verdict === 'ACCEPTED') setQuestion({ ...question, referenceTimeMs: result.cpuMillis })
    } catch (error) {
      setStatusError(describeError(error).message)
    }
    setIsChecking(false)
  }

  return (
    <main className="question-form wrap">
      <Link to="/admin">Question bank</Link>
      <h1>{question ? question.content.title : 'New question'}</h1>
      {question && (
        <div className="question-form__status">
          <p>
            Status: <strong>{STATUSES[question.status]}</strong>
          </p>
          {isPublished ? (
            <>
              <button
                className="button button--quiet"
                type="button"
                onClick={() => changeStatus(archiveQuestion, 'Archived. Players no longer see it.')}
              >
                Archive
              </button>
              <p>Players may be solving it right now. Archive it before you change it.</p>
            </>
          ) : (
            <>
              <button
                className="button button--quiet"
                type="button"
                disabled={isChanged || sending}
                aria-disabled={isChecking}
                onClick={runCheck}
              >
                {isChecking ? 'Checking…' : 'Check our solution'}
              </button>
              <button
                className="button button--quiet"
                type="button"
                disabled={isChanged || isChecking || sending || question.referenceTimeMs === null}
                onClick={() => changeStatus(publishQuestion, 'Published. Players can see it now.')}
              >
                Publish
              </button>
              <p>
                {describeNextStep(isChanged, question)}
              </p>
            </>
          )}
        </div>
      )}
      {statusError && (
        <p className="form-error" role="alert">
          {statusError}
        </p>
      )}
      {check && check.verdict !== 'ACCEPTED' && <FailedCheck check={check} tests={question.content.tests} />}
      <form onSubmit={onSubmit} noValidate aria-label="Question">
        <fieldset disabled={isPublished}>
          <legend>What players read</legend>
          <Field label="Title" {...input('title')} />
          <Field label="Address" hint="Small letters and hyphens, like power-pair" {...input('slug')} />
          <div className="question-form__row">
            <Field as="select" label="Difficulty" {...input('difficulty')}>
              <Options of={DIFFICULTIES} />
            </Field>
            <Field as="select" label="Topic" {...input('topic')}>
              <Options of={TOPICS} />
            </Field>
          </div>
          <Field
            as="textarea"
            label="Statement"
            rows={12}
            hint="An empty line starts a paragraph, a hyphen and a space make a list, and backticks show `code`."
            {...input('statement')}
          />
          {draft.statement.trim() && (
            <div className="question-form__preview" role="group" aria-label="Preview">
              <Statement text={draft.statement} />
            </div>
          )}
        </fieldset>

        <fieldset disabled={isPublished}>
          <legend>The method they write</legend>
          <div className="question-form__row">
            <Field label="Method name" spellCheck={false} {...input('methodName')} />
            <Field as="select" label="Returns" {...input('returnType')}>
              <Types />
            </Field>
          </div>
          <Rows
            name="parameters"
            title="Parameter"
            items={draft.parameters}
            empty={{ name: '', type: 'int' }}
            errors={errors.fields}
            onChange={(parameters) => change({ parameters })}
          >
            {(field) => (
              <div className="question-form__row">
                <Field label="Name" spellCheck={false} {...field('name')} />
                <Field as="select" label="Type" {...field('type')}>
                  <Types />
                </Field>
              </div>
            )}
          </Rows>
          <div className="question-form__row">
            <Field label="Battle time in minutes" type="number" min={5} max={60} {...input('battleMinutes')} />
            <Field
              label="Time limit per test in milliseconds"
              type="number"
              min={500}
              max={5000}
              step={100}
              {...input('timeLimitMs')}
            />
          </div>
        </fieldset>

        <fieldset disabled={isPublished}>
          <legend>Tests</legend>
          <p className="question-form__note">
            Players read the public tests. Order all tests from small to large. Write the arguments as a JSON list, for
            example [[2, 7], 9] for a list of numbers and one number.
          </p>
          <Rows
            name="tests"
            title="Test"
            items={draft.tests}
            empty={{ hidden: true, arguments: '', expected: '' }}
            errors={errors.fields}
            onChange={(tests) => change({ tests })}
          >
            {(field, test, set) => (
              <>
                <div className="question-form__row">
                  <Field as="textarea" label="Arguments" rows={2} spellCheck={false} {...field('arguments')} />
                  <Field as="textarea" label="Right answer" rows={2} spellCheck={false} {...field('expected')} />
                </div>
                <label className="question-form__check">
                  <input
                    type="checkbox"
                    checked={test.hidden}
                    onChange={(event) => set({ hidden: event.target.checked })}
                  />
                  Hidden from players
                </label>
              </>
            )}
          </Rows>
        </fieldset>

        <section className="question-form__solution" aria-label="Our solution">
          <h2>Our solution</h2>
          <p className="question-form__note">Players never see it. It must pass every test within the time limit.</p>
          <CodeEditor
            key={isPublished}
            label="Our solution"
            initialValue={draft.referenceSolution}
            readOnly={isPublished}
            onChange={(referenceSolution) => change({ referenceSolution })}
          />
          {errors.fields.referenceSolution && <p className="field__error">{errors.fields.referenceSolution}</p>}
        </section>

        <div className="question-form__save">
          {!isPublished && (
            <button className="button" type="submit" disabled={sending}>
              {sending ? 'Saving…' : 'Save'}
            </button>
          )}
          <p role="status">{notice}</p>
          {(errors.message || hasFieldErrors) && (
            <p className="form-error" role="alert">
              {errors.message ?? 'Not saved. Please check the marked fields.'}
            </p>
          )}
        </div>
      </form>
    </main>
  )
}

function describeNextStep(isChanged, { referenceTimeMs }) {
  if (isChanged) return 'Save your changes first.'
  if (referenceTimeMs === null) return 'Before you can publish, our solution has to pass every test.'
  return `Our solution passed every test in ${(referenceTimeMs / 1000).toFixed(2)} seconds.`
}

/** The server shortens what a program returns, too. */
const shorten = (text) => (text.length > 1000 ? `${text.slice(0, 1000)}…` : text)

/** Only for admins, because it shows hidden tests. */
function FailedCheck({ check, tests }) {
  return (
    <section className="question-form__check-result" role="alert" aria-label="Our solution failed">
      <h2>{VERDICTS[check.verdict]}</h2>
      <p className="question-form__note">Either our solution or the right answer of a test is wrong.</p>
      {check.compilerMessage ? (
        <CompilerMessage>{check.compilerMessage}</CompilerMessage>
      ) : (
        <ul>
          {check.tests.map(
            (outcome, index) =>
              outcome.verdict !== 'PASSED' && (
                <li key={index}>
                  <h3>
                    Test {index + 1} <Verdict of={outcome.verdict} />
                  </h3>
                  <dl className="example-test">
                    <div>
                      <dt>expected</dt>
                      <dd>{shorten(tests[index].expected)}</dd>
                    </div>
                    <OutcomeRows outcome={outcome} />
                  </dl>
                </li>
              ),
          )}
        </ul>
      )}
    </section>
  )
}

/** A list in which every entry has the same fields. */
function Rows({ name, title, items, empty, errors, onChange, children }) {
  return (
    <>
      <ol className="question-form__rows">
        {items.map((item, index) => {
          const set = (changes) => onChange(items.map((each, at) => (at === index ? { ...each, ...changes } : each)))
          const field = (key) => ({
            name: `${name}[${index}].${key}`,
            value: item[key],
            error: errors[`${name}[${index}].${key}`],
            onChange: (event) => set({ [key]: event.target.value }),
          })
          return (
            <li key={index}>
              <div role="group" aria-label={`${title} ${index + 1}`}>
                <h3>
                  {title} {index + 1}
                </h3>
                {children(field, item, set)}
                <button
                  className="button button--quiet"
                  type="button"
                  aria-label={`Remove ${title.toLowerCase()} ${index + 1}`}
                  onClick={() => onChange(items.filter((_, at) => at !== index))}
                >
                  Remove
                </button>
              </div>
            </li>
          )
        })}
      </ol>
      {errors[name] && <p className="field__error">{errors[name]}</p>}
      {/* The name lets a failed form move the focus here */}
      <button className="button button--quiet" type="button" name={name} onClick={() => onChange([...items, empty])}>
        Add a {title.toLowerCase()}
      </button>
    </>
  )
}

function Options({ of }) {
  return Object.entries(of).map(([key, label]) => (
    <option key={key} value={key}>
      {label}
    </option>
  ))
}

function Types() {
  return VALUE_TYPES.map((type) => <option key={type}>{type}</option>)
}
