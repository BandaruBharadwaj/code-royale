import { useState } from 'react'
import { Link, useNavigate } from 'react-router'

import { startAgainstComputer } from '../api/battles.js'
import { describeError } from '../api/errors.js'
import Brand from '../components/Brand.jsx'
import ExampleBattle from '../components/ExampleBattle.jsx'
import ServerStatus from '../components/ServerStatus.jsx'
import { useSession } from '../session/session.js'
import './LandingPage.css'

const STEPS = [
  {
    title: 'Find a rival',
    text: 'Get matched with someone at your level, send a friend your link, or play the computer.',
  },
  {
    title: 'Start together',
    text: 'After the countdown, both of you see the same Java question at the same moment.',
  },
  {
    title: 'Write and submit',
    text: 'Your code runs against public and hidden tests. You both see how many tests the other has passed.',
  },
  {
    title: 'See why you won',
    text: 'Every point is explained, and the replay shows the code of both sides, step by step.',
  },
]

export default function LandingPage() {
  const isMember = useSession().status === 'member'

  return (
    <div className="landing">
      <header className="landing__top wrap">
        <Brand />
        <div className="landing__account">
          <ServerStatus />
          {!isMember && (
            <Link className="button button--quiet" to="/login">
              Log in
            </Link>
          )}
        </div>
      </header>

      <main>
        <section className="hero wrap">
          <div className="hero__text">
            <h1>Same question. Same clock. One winner.</h1>
            <p className="hero__intro">
              Code Royale is live 1v1 Java battles for students. Beat your rival, climb the ranks,
              and get ready for real interviews on the way.
            </p>
            {isMember ? (
              <div className="hero__actions">
                <Link className="button" to="/arena">
                  Go to the arena
                </Link>
                <HowItWorks />
              </div>
            ) : (
              <PlayNow />
            )}
          </div>
          <ExampleBattle />
        </section>

        <section className="how wrap" id="how">
          <h2>How a battle works</h2>
          <ol className="how__steps">
            {STEPS.map((step) => (
              <li key={step.title}>
                <h3>{step.title}</h3>
                <p>{step.text}</p>
              </li>
            ))}
          </ol>
        </section>

        <section className="fair">
          <div className="wrap fair__grid">
            <div>
              <h2>Correct beats fast. Always.</h2>
              <p>
                A solution that passes every test scores at least 800 points. One that fails a
                single test can never reach 800, however quickly it was sent.
              </p>
            </div>
            <ul className="fair__bars" aria-label="Two example scores out of 1000">
              <ScoreBar name="Asha" detail="all tests passed, sent at 08:00" score={942} correct />
              <ScoreBar name="Chen" detail="two tests failed, sent at 02:00" score={617} />
              <li className="fair__limit" aria-hidden="true">
                800 points
              </li>
            </ul>
          </div>
        </section>
      </main>

      <footer className="landing__foot wrap">Code Royale, a student project.</footer>
    </div>
  )
}

/** From the start page into a battle with one click, because nobody signs up just to have a look. */
function PlayNow() {
  const { status, playAsGuest } = useSession()
  const navigate = useNavigate()
  const [isSending, setIsSending] = useState(false)
  const [error, setError] = useState(null)
  // Until the server has answered, this could be a player who has an account
  const isBusy = isSending || status === 'loading'

  async function play() {
    if (isBusy) return
    setIsSending(true)
    setError(null)
    try {
      await playAsGuest()
    } catch (reason) {
      setError(describeError(reason).message)
      setIsSending(false)
      return
    }
    try {
      const battle = await startAgainstComputer('EASY')
      navigate(`/battle/${battle.id}`)
    } catch {
      // For example because a battle is running in another tab. The arena shows the way there.
      navigate('/arena')
    }
  }

  return (
    <>
      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      <div className="hero__actions">
        <button className="button" type="button" aria-disabled={isBusy} onClick={play}>
          {isSending ? 'Starting…' : 'Play now'}
        </button>
        <Link className="button button--quiet" to="/register">
          Create your account
        </Link>
        <HowItWorks />
      </div>
      <p className="hero__note">
        No account needed. Your first battle is against the computer: an easy question, ten minutes, real tests.
      </p>
    </>
  )
}

function HowItWorks() {
  return (
    <a className="hero__more" href="#how">
      See how a battle works
    </a>
  )
}

function ScoreBar({ name, detail, score, correct = false }) {
  return (
    <li className={`score ${correct ? 'score--correct' : ''}`}>
      <p className="score__label">
        <strong>{name}</strong> {detail}
      </p>
      <div className="score__track">
        <span className="score__fill" style={{ width: `${score / 10}%` }}>
          {score}
        </span>
      </div>
    </li>
  )
}
