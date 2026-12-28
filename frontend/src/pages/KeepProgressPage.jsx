import { Navigate, useNavigate } from 'react-router'

import AccountForm from '../components/AccountForm.jsx'
import { useSession } from '../session/session.js'
import './SignInPage.css'

/** Turns a guest into a player who can sign in anywhere. */
export default function KeepProgressPage() {
  const { user, signUpGuest } = useSession()
  const navigate = useNavigate()

  async function keep(account) {
    await signUpGuest(account)
    navigate('/arena', { replace: true })
  }

  if (!user.guest) return <Navigate to="/arena" replace />
  return (
    <main className="sign-in wrap">
      <div className="sign-in__panel">
        <h1>Keep your progress</h1>
        <p className="sign-in__intro">
          Your battles, XP and achievements stay. With an email and a password, you can use them on every computer.
        </p>
        <AccountForm onSend={keep} />
      </div>
    </main>
  )
}
