import { useState } from 'react'
import { useNavigate } from 'react-router'

import { createChallenge, startAgainstComputer, startSearch } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import CurrentBattle from './CurrentBattle.jsx'
import Difficulty from './Difficulty.jsx'
import { DIFFICULTIES } from './questionLabels.js'
import './StartBattle.css'

/**
 * Choose a difficulty, then a random opponent, a friend or the computer. Or go back to a battle that is still
 * open. The page for searching passes `onSearch`, all others lead there.
 */
export default function StartBattle({ onSearch }) {
  const navigate = useNavigate()
  const [difficulty, setDifficulty] = useState('MEDIUM')
  const [sending, setSending] = useState(null)
  const [error, setError] = useState(null)

  async function start(kind) {
    if (sending) return
    setSending(kind)
    setError(null)
    try {
      if (kind === 'random') {
        const search = await startSearch(difficulty)
        if (onSearch) onSearch(search)
        else navigate('/battle/find')
      } else if (kind === 'computer') {
        const battle = await startAgainstComputer(difficulty)
        navigate(`/battle/${battle.id}`)
      } else {
        const lobby = await createChallenge(difficulty)
        navigate(`/battle/lobby/${lobby.inviteCode}`)
      }
    } catch (reason) {
      setError(describeError(reason).message)
      setSending(null)
    }
  }

  return (
    <div className="start-battle">
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {/* After a refusal it looks again, because an open lobby may be the reason */}
      <CurrentBattle key={error} />
      <fieldset>
        <legend>Difficulty</legend>
        {Object.keys(DIFFICULTIES).map((level) => (
          <label key={level}>
            <input
              type="radio"
              name="difficulty"
              value={level}
              checked={difficulty === level}
              onChange={() => setDifficulty(level)}
            />
            <Difficulty level={level} />
          </label>
        ))}
      </fieldset>
      <div className="start-battle__actions">
        <button className="button" type="button" aria-disabled={Boolean(sending)} onClick={() => start('random')}>
          {sending === 'random' ? 'Joining…' : 'Find a match'}
        </button>
        <button
          className="button button--quiet"
          type="button"
          aria-disabled={Boolean(sending)}
          onClick={() => start('friend')}
        >
          {sending === 'friend' ? 'Opening…' : 'Challenge a friend'}
        </button>
        <button
          className="button button--quiet"
          type="button"
          aria-disabled={Boolean(sending)}
          onClick={() => start('computer')}
        >
          {sending === 'computer' ? 'Starting…' : 'Play the computer'}
        </button>
      </div>
    </div>
  )
}
