import { Link, useLocation } from 'react-router'

import Brand from '../components/Brand.jsx'
import Field from '../components/Field.jsx'
import GuestEntry from '../components/GuestEntry.jsx'
import { useForm } from '../components/useForm.js'
import { useSession } from '../session/session.js'
import './SignInPage.css'

export default function LoginPage() {
  const { login } = useSession()
  const location = useLocation()
  // After signing in, VisitorsOnly leads on to the arena or the page the player wanted
  const { errors, sending, onSubmit } = useForm(login)

  return (
    <main className="sign-in wrap">
      <Brand />
      <div className="sign-in__panel">
        <h1>Log in</h1>
        <form onSubmit={onSubmit} noValidate>
          {errors.message && (
            <p className="form-error" role="alert">
              {errors.message}
            </p>
          )}
          <Field label="Email" name="email" type="email" autoComplete="username" error={errors.fields.email} />
          <Field
            label="Password"
            name="password"
            type="password"
            autoComplete="current-password"
            error={errors.fields.password}
          />
          <button className="button" type="submit" disabled={sending}>
            {sending ? 'Logging in…' : 'Log in'}
          </button>
        </form>
        <p className="sign-in__other">
          New here?{' '}
          <Link to="/register" state={location.state}>
            Create an account
          </Link>
        </p>
        <GuestEntry />
      </div>
    </main>
  )
}
