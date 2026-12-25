import { Link } from 'react-router'

import { listAllQuestions } from '../api/adminQuestions.js'
import Difficulty from '../components/Difficulty.jsx'
import PageState from '../components/PageState.jsx'
import { STATUSES, TOPICS } from '../components/questionLabels.js'
import { useLoaded } from '../components/useLoaded.js'
import './AdminQuestionsPage.css'

export default function AdminQuestionsPage() {
  const { data: questions, error } = useLoaded(listAllQuestions)

  if (!questions) return <PageState error={error} title="No questions to show" />
  return (
    <main className="admin-list wrap">
      <div className="admin-list__head">
        <h1>Question bank</h1>
        <Link className="button" to="/admin/questions/new">
          New question
        </Link>
      </div>
      <div className="admin-list__table">
        <table>
          <thead>
            <tr>
              <th scope="col">Title</th>
              <th scope="col">Status</th>
              <th scope="col">Difficulty</th>
              <th scope="col">Topic</th>
              <th scope="col">Tests</th>
            </tr>
          </thead>
          <tbody>
            {questions.map((question) => (
              <tr key={question.id}>
                <th scope="row">
                  <Link to={`/admin/questions/${question.id}`}>{question.title}</Link>
                </th>
                <td>{STATUSES[question.status]}</td>
                <td>
                  <Difficulty level={question.difficulty} />
                </td>
                <td>{TOPICS[question.topic]}</td>
                <td>
                  {question.publicTests} public, {question.hiddenTests} hidden
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </main>
  )
}
