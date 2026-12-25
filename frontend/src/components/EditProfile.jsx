import { updateMyProfile } from '../api/players.js'
import { useSession } from '../session/session.js'
import Avatar from './Avatar.jsx'
import { AVATARS } from './avatars.js'
import Field from './Field.jsx'
import { useForm } from './useForm.js'
import './EditProfile.css'

export default function EditProfile({ onClose }) {
  const { user, setUser } = useSession()
  const { errors, sending, onSubmit } = useForm(async (values) => {
    // A form sends line breaks as \r\n, but the backend stores \n
    setUser(await updateMyProfile({ ...values, bio: values.bio.replaceAll('\r\n', '\n') }))
    onClose()
  })

  return (
    <form className="edit-profile" onSubmit={onSubmit} noValidate aria-label="Edit profile">
      {errors.message && (
        <p className="form-error" role="alert">
          {errors.message}
        </p>
      )}
      <Field
        label="Display name"
        name="displayName"
        defaultValue={user.displayName}
        autoComplete="nickname"
        autoFocus
        error={errors.fields.displayName}
      />
      <Field
        as="textarea"
        label="Bio"
        name="bio"
        rows={4}
        defaultValue={user.bio ?? ''}
        hint="Up to 300 characters. Everyone who plays can read it."
        error={errors.fields.bio}
      />
      <fieldset className="avatar-picker">
        <legend>Avatar</legend>
        <div className="avatar-picker__options">
          {Object.entries(AVATARS).map(([key, { label }]) => (
            <label key={key}>
              <input type="radio" name="avatarKey" value={key} defaultChecked={key === user.avatarKey} />
              <Avatar avatarKey={key} />
              {label}
            </label>
          ))}
        </div>
      </fieldset>
      {errors.fields.avatarKey && <p className="field__error">{errors.fields.avatarKey}</p>}
      <div className="edit-profile__actions">
        <button className="button" type="submit" disabled={sending}>
          {sending ? 'Saving…' : 'Save'}
        </button>
        <button className="button button--quiet" type="button" onClick={onClose}>
          Cancel
        </button>
      </div>
    </form>
  )
}
