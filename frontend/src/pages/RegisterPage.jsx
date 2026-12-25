import { Link, useLocation } from 'react-router'

import Brand from '../components/Brand.jsx'
import Field from '../components/Field.jsx'
import { useForm } from '../components/useForm.js'
import { useSession } from '../session/session.js'
import './SignInPage.css'

export default function RegisterPage() {
  const { register } = useSession()
  const location = useLocation()
  const { errors, sending, onSubmit } = useForm(register)

  return (
    <main className="sign-in wrap">
      <Brand />
      <div className="sign-in__panel">
        <h1>Create your account</h1>
        <form onSubmit={onSubmit} noValidate>
          {errors.message && (
            <p className="form-error" role="alert">
              {errors.message}
            </p>
          )}
          <Field
            label="Email"
            name="email"
            type="email"
            autoComplete="username"
            hint="Only you can see it."
            error={errors.fields.email}
          />
          <Field
            label="Username"
            name="username"
            autoComplete="off"
            autoCapitalize="none"
            spellCheck={false}
            hint="Your name in every battle. It cannot be changed later."
            error={errors.fields.username}
          />
          <Field
            label="Password"
            name="password"
            type="password"
            autoComplete="new-password"
            hint="At least 10 characters. Keep it safe: there is no reset yet."
            error={errors.fields.password}
          />
          <button className="button" type="submit" disabled={sending}>
            {sending ? 'Creating account…' : 'Create account'}
          </button>
        </form>
        <p className="sign-in__other">
          Already playing?{' '}
          <Link to="/login" state={location.state}>
            Log in
          </Link>
        </p>
      </div>
    </main>
  )
}
