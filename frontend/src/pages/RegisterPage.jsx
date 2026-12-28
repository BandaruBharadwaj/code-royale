import { Link, useLocation } from 'react-router'

import AccountForm from '../components/AccountForm.jsx'
import Brand from '../components/Brand.jsx'
import GuestEntry from '../components/GuestEntry.jsx'
import { useSession } from '../session/session.js'
import './SignInPage.css'

export default function RegisterPage() {
  const { register } = useSession()
  const location = useLocation()

  return (
    <main className="sign-in wrap">
      <Brand />
      <div className="sign-in__panel">
        <h1>Create your account</h1>
        <AccountForm onSend={register} />
        <p className="sign-in__other">
          Already playing?{' '}
          <Link to="/login" state={location.state}>
            Log in
          </Link>
        </p>
        <GuestEntry />
      </div>
    </main>
  )
}
