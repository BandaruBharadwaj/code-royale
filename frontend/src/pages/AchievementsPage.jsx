import { getAchievements } from '../api/progress.js'
import AchievementIcon from '../components/AchievementIcon.jsx'
import LevelProgress from '../components/LevelProgress.jsx'
import PageState from '../components/PageState.jsx'
import ProgressBar from '../components/ProgressBar.jsx'
import { formatNumber } from '../components/progressLabels.js'
import { useLoaded } from '../components/useLoaded.js'
import { useProgress } from '../progress/progress.js'
import './AchievementsPage.css'

const DAY = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'long', year: 'numeric' })

export default function AchievementsPage() {
  const { progress } = useProgress()
  const { data: achievements, error } = useLoaded(getAchievements)

  if (!achievements) return <PageState error={error} title="No achievements to show" />
  const unlocked = achievements.filter((one) => one.unlockedAt)
  return (
    <main className="achievements wrap">
      <div className="achievements__head">
        <div>
          <h1>Achievements</h1>
          <p>
            {unlocked.length} of {achievements.length} unlocked. Each of them brings XP once.
          </p>
        </div>
        {progress && <LevelProgress progress={progress.progress} />}
      </div>
      <ul className="achievements__list">
        {achievements.map((achievement) => (
          <Achievement key={achievement.code} achievement={achievement} />
        ))}
      </ul>
    </main>
  )
}

function Achievement({ achievement: { title, description, goal, progress, xp, unlockedAt } }) {
  return (
    <li data-unlocked={Boolean(unlockedAt)}>
      <AchievementIcon isUnlocked={Boolean(unlockedAt)} />
      <div>
        <h2>{title}</h2>
        <p>{description}</p>
        {unlockedAt ? (
          <p>Unlocked on {DAY.format(new Date(unlockedAt))}</p>
        ) : (
          <Way title={title} progress={progress} goal={goal} />
        )}
      </div>
      <p className="achievements__xp">+{xp} XP</p>
    </li>
  )
}

function Way({ title, progress, goal }) {
  // Possible for players who were here before there were achievements
  if (progress >= goal) return <p>You have reached this. It unlocks with your next solved question or battle.</p>
  if (goal === 1) return null
  return (
    <div className="achievements__way">
      <ProgressBar label={title} value={progress} max={goal} />
      <span>
        {formatNumber(progress)} of {formatNumber(goal)}
      </span>
    </div>
  )
}
