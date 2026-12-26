import { useCallback } from 'react'
import { Link, useParams } from 'react-router'

import { getQuestion } from '../api/questions.js'
import PageState from '../components/PageState.jsx'
import { useAttempt } from '../components/useAttempt.js'
import { useLoaded } from '../components/useLoaded.js'
import Workbench from '../components/Workbench.jsx'

export default function QuestionPage() {
  const { slug } = useParams()
  const { data: question, error } = useLoaded(useCallback((signal) => getQuestion(slug, signal), [slug]))

  if (!question) return <PageState error={error} title="No question to show" />
  return <Question key={question.slug} question={question} />
}

function Question({ question }) {
  const { attempt, start } = useAttempt(question.slug)
  const waitsFor = attempt?.isWaiting ? attempt.kind : null

  return (
    <Workbench
      question={question}
      draftKey={question.slug}
      attempt={attempt}
      onSend={start}
      run={{ label: waitsFor === 'run' ? 'Running…' : 'Run', isBusy: waitsFor !== null }}
      submit={{ label: waitsFor === 'submit' ? 'Checking…' : 'Submit', isBusy: waitsFor !== null }}
      above={<Link to="/practice">All questions</Link>}
    />
  )
}
