import './BattleRecord.css'

/** Rating and results of a player. The places stay empty until the numbers are loaded. */
export default function BattleRecord({ player, error }) {
  if (error) return <p className="record__error">The rating and results could not be loaded.</p>
  return (
    <dl className="record">
      <Number label="Rating" value={player?.rating} />
      <Number label="Won" value={player?.wins} />
      <Number label="Lost" value={player?.losses} />
      <Number label="Drawn" value={player?.draws} />
    </dl>
  )
}

function Number({ label, value }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd>{value ?? '–'}</dd>
    </div>
  )
}
