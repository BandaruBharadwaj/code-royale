import { AVATARS } from './avatars.js'
import './Avatar.css'

/** Decorative: the player's name always stands next to it. */
export default function Avatar({ avatarKey, size = 'medium' }) {
  const { color, path } = AVATARS[avatarKey] ?? AVATARS.bolt

  return (
    <span className={`avatar avatar--${size}`} style={{ '--avatar': color }} aria-hidden="true">
      <svg viewBox="0 0 48 48">
        <path d={path} fill="currentColor" fillRule="evenodd" />
      </svg>
    </span>
  )
}
