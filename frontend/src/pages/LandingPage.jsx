import { Link } from 'react-router'

import Brand from '../components/Brand.jsx'
import ExampleBattle from '../components/ExampleBattle.jsx'
import ServerStatus from '../components/ServerStatus.jsx'
import { useSession } from '../session/session.js'
import './LandingPage.css'

const STEPS = [
  {
    title: 'Find a rival',
    text: 'Send a friend your challenge link, or get matched with someone at your level.',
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
    text: 'The result shows every point: correctness, time and efficiency.',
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
            <div className="hero__actions">
              <Link className="button" to={isMember ? '/arena' : '/register'}>
                {isMember ? 'Go to the arena' : 'Create your account'}
              </Link>
              <a className="hero__more" href="#how">
                See how a battle works
              </a>
            </div>
            <p className="hero__note">
              The arena is being built.{' '}
              {isMember
                ? 'You can already meet an opponent, but the battle itself is not open yet.'
                : 'You can already sign up, practise and meet an opponent. The battle itself is not open yet.'}
            </p>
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
                <span>800 points</span>
              </li>
            </ul>
          </div>
        </section>
      </main>

      <footer className="landing__foot wrap">Code Royale, a student project in development.</footer>
    </div>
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
