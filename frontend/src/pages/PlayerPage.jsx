import { useCallback, useState } from 'react'
import { useParams, useSearchParams } from 'react-router'

import { getAchievementsOf } from '../api/progress.js'
import AchievementIcon from '../components/AchievementIcon.jsx'
import Avatar from '../components/Avatar.jsx'
import BattleRecord from '../components/BattleRecord.jsx'
import EditProfile from '../components/EditProfile.jsx'
import { count, formatNumber, RANKS } from '../components/progressLabels.js'
import RankBadge from '../components/RankBadge.jsx'
import { useLoaded } from '../components/useLoaded.js'
import { usePlayer } from '../components/usePlayer.js'
import { useSession } from '../session/session.js'
import './PlayerPage.css'

const MONTH = new Intl.DateTimeFormat('en', { month: 'long', year: 'numeric' })

export default function PlayerPage() {
  const { username } = useParams()
  // The key gives every player a fresh page, without leftovers from the one before
  return <Player key={username.toLowerCase()} username={username} />
}

function Player({ username }) {
  const { user } = useSession()
  const isMe = user.username.toLowerCase() === username.toLowerCase()
  const loaded = usePlayer(username)
  // In the address, so that other pages can link to the form
  const [search, setSearch] = useSearchParams()
  const isEditing = isMe && search.has('edit')
  // Afterwards the keyboard focus returns to the button
  const [hasEdited, setHasEdited] = useState(false)
  const player = isMe ? user : loaded.player

  function closeForm() {
    setHasEdited(true)
    setSearch({}, { replace: true })
  }

  if (loaded.error && !isMe) {
    return (
      <main className="profile wrap" role="alert">
        <h1>No profile to show</h1>
        <p>{loaded.error}</p>
      </main>
    )
  }
  if (!player) {
    return (
      <main className="profile wrap">
        <p role="status">Loading profile…</p>
      </main>
    )
  }
  return (
    <main className="profile wrap">
      <div className="profile__head">
        <Avatar avatarKey={player.avatarKey} size="large" />
        <div>
          <h1>{player.displayName}</h1>
          <p>
            @{player.username}, playing since {MONTH.format(new Date(player.memberSince))}
          </p>
        </div>
      </div>
      {isEditing ? (
        <EditProfile onClose={closeForm} />
      ) : (
        <>
          {loaded.player && <Rank player={loaded.player} />}
          <div className="profile__record">
            <BattleRecord {...loaded} />
          </div>
          <p className="profile__bio">{player.bio ?? (isMe ? 'You have not written a bio yet.' : 'No bio yet.')}</p>
          {isMe && (
            <button
              className="button"
              type="button"
              autoFocus={hasEdited}
              onClick={() => setSearch({ edit: '' })}
            >
              Edit profile
            </button>
          )}
          <Unlocked username={username} />
        </>
      )}
    </main>
  )
}

function Rank({ player: { rank, level, xp, bestStreak } }) {
  return (
    <div className="profile__rank">
      <RankBadge rank={rank} />
      <div>
        <h2>{RANKS[rank]}</h2>
        <p>
          Level {level}, {formatNumber(xp)} XP
          {bestStreak > 0 && `, best streak ${count(bestStreak, 'day')}`}
        </p>
      </div>
    </div>
  )
}

/** Left out if it cannot be loaded, because the rest of the page is still useful. */
function Unlocked({ username }) {
  const { data: achievements } = useLoaded(useCallback((signal) => getAchievementsOf(username, signal), [username]))

  if (!achievements?.length) return null
  return (
    <section className="profile__unlocked">
      <h2>Achievements</h2>
      <ul>
        {achievements.map(({ code, title, description }) => (
          <li key={code}>
            <AchievementIcon isUnlocked />
            <div>
              <strong>{title}</strong>
              <p>{description}</p>
            </div>
          </li>
        ))}
      </ul>
    </section>
  )
}
