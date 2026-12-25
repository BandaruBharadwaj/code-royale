import { Link } from 'react-router'

import Avatar from '../components/Avatar.jsx'
import { useSession } from '../session/session.js'
import './ArenaPage.css'

export default function ArenaPage() {
  const { user } = useSession()

  return (
    <main className="arena wrap">
      <section>
        <h1>Ready, {user.displayName}?</h1>
        <p className="arena__note">
          The arena opens soon. First come the questions and the code editor, then battles against
          your friends.
        </p>
      </section>
      <section className="player-card" aria-label="Your player card">
        <Avatar avatarKey={user.avatarKey} size="large" />
        <div>
          <p className="player-card__name">{user.displayName}</p>
          <p className="player-card__username">@{user.username}</p>
          <Link className="button button--quiet" to={`/players/${user.username}`}>
            View profile
          </Link>
        </div>
      </section>
    </main>
  )
}
