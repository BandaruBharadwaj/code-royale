import './AchievementIcon.css'

/** A medal, or a lock as long as the achievement is not unlocked. */
export default function AchievementIcon({ isUnlocked }) {
  return (
    <svg className="achievement-icon" viewBox="0 0 48 48" data-unlocked={isUnlocked} aria-hidden="true">
      {isUnlocked ? (
        <path d="M24 5l5 5 7-1 1 7 6 5-4 6 2 7-7 2-3 6-7-3-7 3-3-6-7-2 2-7-4-6 6-5 1-7 7 1zM15 24l7 7 12-13-3-3-9 10-4-4z" />
      ) : (
        <path d="M14 20v-5a10 10 0 0 1 20 0v5h4v22H10V20zM19 20h10v-5a5 5 0 0 0-10 0z" />
      )}
    </svg>
  )
}
