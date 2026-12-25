import { Link } from 'react-router'

import Avatar from '../components/Avatar.jsx'
import StartBattle from '../components/StartBattle.jsx'
import { useSession } from '../session/session.js'
import './ArenaPage.css'

export default function ArenaPage() {
  const { user } = useSession()

  return (
    <main className="arena wrap">
      <section>
        <h1>Ready, {user.displayName}?</h1>
        <StartBattle />
        <p className="arena__note">
          You can already meet your opponent. The battle itself opens soon. Until then, get to
          know the questions in the <Link to="/practice">practice arena</Link>.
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
