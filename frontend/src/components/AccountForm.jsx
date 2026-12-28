import Field from './Field.jsx'
import { useForm } from './useForm.js'

/** Email, username and password, for new players and for guests who want to keep their account. */
export default function AccountForm({ onSend }) {
  const { errors, sending, onSubmit } = useForm(onSend)

  return (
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
  )
}
