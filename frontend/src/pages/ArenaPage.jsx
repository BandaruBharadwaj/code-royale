import { Link } from 'react-router'

import Avatar from '../components/Avatar.jsx'
import BattleRecord from '../components/BattleRecord.jsx'
import Collected from '../components/Collected.jsx'
import GuestHint from '../components/GuestHint.jsx'
import LastBattles from '../components/LastBattles.jsx'
import StartBattle from '../components/StartBattle.jsx'
import { usePlayer } from '../components/usePlayer.js'
import { useSession } from '../session/session.js'
import './ArenaPage.css'

export default function ArenaPage() {
  const { user } = useSession()
  const loaded = usePlayer(user.username)

  return (
    <main className="arena wrap">
      <section>
        <h1>Ready, {user.displayName}?</h1>
        <StartBattle />
        <p className="arena__note">
          Both sides get the same question at the same moment. Battles against the computer are practice and never
          change your rating. To warm up without a clock, visit the <Link to="/practice">practice arena</Link>.
        </p>
      </section>
      <section className="player-card" aria-label="Your player card">
        <div className="player-card__head">
          <Avatar avatarKey={user.avatarKey} size="large" />
          <div>
            <p className="player-card__name">{user.displayName}</p>
            <p className="player-card__username">@{user.username}</p>
            <Link className="button button--quiet" to={`/players/${user.username}`}>
              View profile
            </Link>
          </div>
        </div>
        <Collected username={user.username} />
        <BattleRecord {...loaded} />
      </section>
      <div className="arena__more">
        <GuestHint />
        <LastBattles />
      </div>
    </main>
  )
}
