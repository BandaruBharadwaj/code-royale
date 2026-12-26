import { useState } from 'react'
import { useParams } from 'react-router'

import Avatar from '../components/Avatar.jsx'
import BattleRecord from '../components/BattleRecord.jsx'
import EditProfile from '../components/EditProfile.jsx'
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
  // 'before', 'now' or 'done'. Afterwards the keyboard focus returns to the button.
  const [editing, setEditing] = useState('before')
  const player = isMe ? user : loaded.player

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
      {isMe && editing === 'now' ? (
        <EditProfile onClose={() => setEditing('done')} />
      ) : (
        <>
          <div className="profile__record">
            <BattleRecord {...loaded} />
          </div>
          <p className="profile__bio">{player.bio ?? (isMe ? 'You have not written a bio yet.' : 'No bio yet.')}</p>
          {isMe && (
            <button
              className="button"
              type="button"
              autoFocus={editing === 'done'}
              onClick={() => setEditing('now')}
            >
              Edit profile
            </button>
          )}
        </>
      )}
    </main>
  )
}
