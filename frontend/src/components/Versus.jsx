import Avatar from './Avatar.jsx'
import './Versus.css'

const STATES = { JOINED: 'Not ready yet', READY: 'Ready', LEFT: 'Has left' }

/**
 * You on the left in blue, the opponent on the right in violet, and the clock in between. `notes`
 * are two texts to show instead of the states.
 */
export default function Versus({ you, opponent, showStates, notes, children }) {
  const [yours, theirs] = notes ?? [you, opponent].map((player) => showStates && STATES[player?.state])
  return (
    <div className="versus">
      <Card player={you} side="you" label="You" note={yours} isReady={showStates && you.state === 'READY'} />
      <div className="versus__middle">{children}</div>
      {opponent ? (
        <Card
          player={opponent}
          side="rival"
          label="Opponent"
          note={theirs}
          isReady={showStates && opponent.state === 'READY'}
        />
      ) : (
        <div className="versus__card versus__card--empty">
          <p>Your friend</p>
        </div>
      )}
    </div>
  )
}

function Card({ player, side, label, note, isReady }) {
  return (
    <section className={`versus__card versus__card--${side}`} aria-label={label}>
      <Avatar avatarKey={player.avatarKey} size="large" />
      <div className="versus__who">
        <p className="versus__name">{player.displayName}</p>
        <p className="versus__rating">{player.rating === null ? 'Computer' : `Rating ${player.rating}`}</p>
        {note && (
          <p className="versus__state" data-ready={isReady}>
            {note}
          </p>
        )}
      </div>
    </section>
  )
}
