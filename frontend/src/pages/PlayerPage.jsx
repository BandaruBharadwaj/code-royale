import { useEffect, useState } from 'react'
import { useParams } from 'react-router'

import { describeError } from '../api/errors.js'
import { getPlayer } from '../api/players.js'
import Avatar from '../components/Avatar.jsx'
import EditProfile from '../components/EditProfile.jsx'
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
  const [loaded, setLoaded] = useState({ player: null, error: null })
  // 'before', 'now' or 'done'. Afterwards the keyboard focus returns to the button.
  const [editing, setEditing] = useState('before')
  const player = isMe ? user : loaded.player

  useEffect(() => {
    if (isMe) return undefined
    const abort = new AbortController()
    getPlayer(username, abort.signal).then(
      (found) => setLoaded({ player: found, error: null }),
      (error) => {
        if (!abort.signal.aborted) setLoaded({ player: null, error: describeError(error).message })
      },
    )
    return () => abort.abort()
  }, [isMe, username])

  if (loaded.error) {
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
