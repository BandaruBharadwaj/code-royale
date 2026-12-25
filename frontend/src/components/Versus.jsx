import Avatar from './Avatar.jsx'
import './Versus.css'

const STATES = { JOINED: 'Not ready yet', READY: 'Ready', LEFT: 'Has left' }

/** You on the left in blue, the opponent on the right in violet, and the clock in between. */
export default function Versus({ you, opponent, showStates, children }) {
  return (
    <div className="versus">
      <Card player={you} side="you" label="You" state={showStates && STATES[you.state]} />
      <div className="versus__middle">{children}</div>
      {opponent ? (
        <Card player={opponent} side="rival" label="Opponent" state={showStates && STATES[opponent.state]} />
      ) : (
        <div className="versus__card versus__card--empty">
          <p>Your friend</p>
        </div>
      )}
    </div>
  )
}

function Card({ player, side, label, state }) {
  return (
    <section className={`versus__card versus__card--${side}`} aria-label={label}>
      <Avatar avatarKey={player.avatarKey} size="large" />
      <div className="versus__who">
        <p className="versus__name">{player.displayName}</p>
        <p className="versus__rating">Rating {player.rating}</p>
        {state && (
          <p className="versus__state" data-ready={player.state === 'READY'}>
            {state}
          </p>
        )}
      </div>
    </section>
  )
}
