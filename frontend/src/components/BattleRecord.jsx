import './BattleRecord.css'

/** Rating, results and XP of a player. The places stay empty until the numbers are loaded. */
export default function BattleRecord({ player, error }) {
  if (error) return <p className="record__error">The rating and results could not be loaded.</p>
  return (
    <dl className="record">
      <Number label="Rating" value={player?.rating} />
      <Number label="Won" value={player?.wins} />
      <Number label="Lost" value={player?.losses} />
      <Number label="Drawn" value={player?.draws} />
      <Number label="XP" value={player?.xp} isReward />
    </dl>
  )
}

function Number({ label, value, isReward }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd className={isReward ? 'record__xp' : undefined}>{value ?? '–'}</dd>
    </div>
  )
}
