import { useCallback, useState } from 'react'
import { Link, useParams } from 'react-router'

import { getChallenge, joinChallenge } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import Avatar from '../components/Avatar.jsx'
import CurrentBattle from '../components/CurrentBattle.jsx'
import Difficulty from '../components/Difficulty.jsx'
import Meeting from '../components/Meeting.jsx'
import PageState from '../components/PageState.jsx'
import { useLoaded } from '../components/useLoaded.js'
import './LobbyPage.css'

export default function LobbyPage() {
  const { code } = useParams()
  // The key gives every challenge a fresh page
  return <Lobby key={code} code={code} />
}

function Lobby({ code }) {
  const load = useCallback((signal) => getChallenge(code, signal), [code])
  const { data: challenge, error } = useLoaded(load)
  const [joined, setJoined] = useState(null)
  const battleId = joined?.id ?? challenge?.battleId

  if (battleId) return <Meeting battleId={battleId} />
  if (!challenge) return <PageState error={error} title="No challenge to show" />
  return <Invitation code={code} challenge={challenge} onJoined={setJoined} />
}

function Invitation({ code, challenge, onJoined }) {
  const { challenger } = challenge
  const [sending, setSending] = useState(false)
  const [error, setError] = useState(null)

  async function accept() {
    if (sending) return
    setSending(true)
    setError(null)
    try {
      onJoined(await joinChallenge(code))
    } catch (reason) {
      setError(describeError(reason).message)
      setSending(false)
    }
  }

  return (
    <main className="invitation wrap">
      <Avatar avatarKey={challenger.avatarKey} size="large" />
      <h1>{challenger.displayName} challenges you</h1>
      <p>
        Both of you get the same Java question at the same moment. The better solution wins.
      </p>
      <p>
        <Difficulty level={challenge.difficulty} />
      </p>
      {error && (
        <>
          <p className="form-error" role="alert">
            {error}
          </p>
          <CurrentBattle />
        </>
      )}
      <div className="invitation__actions">
        <button className="button" type="button" aria-disabled={sending} onClick={accept}>
          {sending ? 'Joining…' : 'Accept the challenge'}
        </button>
        <Link className="button button--quiet" to="/arena">
          Not now
        </Link>
      </div>
    </main>
  )
}
