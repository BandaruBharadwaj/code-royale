import { useCallback } from 'react'
import { Link, useSearchParams } from 'react-router'

import { getLeaderboard } from '../api/leaderboards.js'
import Avatar from '../components/Avatar.jsx'
import { formatNumber, RANKS } from '../components/progressLabels.js'
import { useLoaded } from '../components/useLoaded.js'
import './LeaderboardPage.css'

const BOARDS = {
  MONTH: { label: 'This month', points: 'XP', empty: 'Nobody has earned XP in this month yet. You could be the first.' },
  RATING: { label: 'Rating', points: 'Rating', empty: 'Nobody has finished a battle yet. You could be the first.' },
  XP: { label: 'All time', points: 'XP', empty: 'Nobody has earned XP yet. You could be the first.' },
}

const MONTH = new Intl.DateTimeFormat('en', { month: 'long', year: 'numeric', timeZone: 'UTC' })

const DAY_AND_TIME = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'long', hour: 'numeric', minute: '2-digit' })

const nameOf = (month) => MONTH.format(new Date(`${month}-01T00:00:00Z`))

export default function LeaderboardPage() {
  // In the address, so that going back from a player keeps the choice
  const [choice] = useSearchParams()
  const board = Object.hasOwn(BOARDS, choice.get('board')) ? choice.get('board') : 'MONTH'
  const month = board === 'MONTH' ? choice.get('month') : null
  const load = useCallback((signal) => getLeaderboard(board, month, signal), [board, month])
  const { data: ranking, error } = useLoaded(load)

  return (
    <main className="ranking wrap">
      <h1>Leaderboard</h1>
      <nav className="ranking__boards" aria-label="Leaderboards">
        {Object.entries(BOARDS).map(([key, { label }]) => (
          <Link key={key} to={`?board=${key}`} replace aria-current={key === board && month === null ? 'page' : undefined}>
            {label}
          </Link>
        ))}
      </nav>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {!error && !ranking && <p role="status">Loading…</p>}
      {ranking && (
        <>
          {ranking.season && <Season season={ranking.season} />}
          <Ranking {...ranking} {...BOARDS[board]} />
        </>
      )}
    </main>
  )
}

function Season({ season: { month, endsAt, isOver, previous, next } }) {
  return (
    <div className="ranking__season">
      <div>
        <h2>{nameOf(month)}</h2>
        <p>
          {isOver
            ? 'This month is over.'
            : `Only XP from this month count. It ends on ${DAY_AND_TIME.format(new Date(endsAt))}.`}
        </p>
      </div>
      {previous && (
        <Link className="button button--quiet" to={`?board=MONTH&month=${previous}`} replace>
          {nameOf(previous)}
        </Link>
      )}
      {next && (
        <Link className="button button--quiet" to={`?board=MONTH&month=${next}`} replace>
          {nameOf(next)}
        </Link>
      )}
    </div>
  )
}

function Ranking({ players, you, points, empty, season }) {
  if (players.length === 0) return <p>{season?.isOver ? 'Nobody earned XP in this month.' : empty}</p>
  const isListed = players.some(({ username }) => username === you?.username)
  return (
    <>
      <table className="ranking__table">
        <thead>
          <tr>
            <th scope="col">Place</th>
            <th scope="col">Player</th>
            <th scope="col">Rank</th>
            <th scope="col">{points}</th>
          </tr>
        </thead>
        <tbody>
          {players.map((player, index) => (
            <Player key={player.username} player={player} index={index} isYou={player.username === you?.username} />
          ))}
        </tbody>
        {you && !isListed && (
          <tbody className="ranking__far">
            <Player player={you} index={players.length} isYou />
          </tbody>
        )}
      </table>
      {!you && <p className="ranking__note">You are not in this ranking{season?.isOver ? '' : ' yet'}.</p>}
    </>
  )
}

function Player({ player, index, isYou }) {
  const { place, username, displayName, avatarKey, level, rank, points } = player
  return (
    <tr className={isYou ? 'ranking__you' : undefined} style={{ '--delay': `${Math.min(index, 12) * 40}ms` }}>
      <td>{place}</td>
      <th scope="row">
        <Link to={`/players/${username}`}>
          <Avatar avatarKey={avatarKey} size="small" />
          <span>
            {displayName}
            {isYou && ' (you)'}
          </span>
        </Link>
      </th>
      <td>
        {RANKS[rank]}, level {level}
      </td>
      <td>{formatNumber(points)}</td>
    </tr>
  )
}
