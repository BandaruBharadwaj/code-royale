import { useCallback } from 'react'
import { useParams } from 'react-router'

import { getWholeQuestion } from '../api/adminQuestions.js'
import PageState from '../components/PageState.jsx'
import QuestionForm from '../components/QuestionForm.jsx'
import { useLoaded } from '../components/useLoaded.js'

export default function AdminQuestionPage() {
  const { id } = useParams()
  const { data: question, error } = useLoaded(useCallback((signal) => getWholeQuestion(id, signal), [id]))

  if (!question) return <PageState error={error} title="No question to show" />
  return <QuestionForm key={question.id} question={question} />
}
