import { AVATARS } from './avatars.js'
import './Avatar.css'

/** Decorative: the player's name always stands next to it. */
export default function Avatar({ avatarKey, size = 'medium' }) {
  const key = Object.hasOwn(AVATARS, avatarKey) ? avatarKey : 'bolt'

  return (
    <span className={`avatar avatar--${size}`} style={{ '--avatar': `var(--avatar-${key})` }} aria-hidden="true">
      <svg viewBox="0 0 48 48">
        <path d={AVATARS[key].path} fill="currentColor" fillRule="evenodd" />
      </svg>
    </span>
  )
}
