import { useSyncExternalStore } from 'react'
import { Link, useLocation } from 'react-router'

import App from '../App.jsx'
import Brand from '../components/Brand.jsx'
import '../pages/SignInPage.css'
import './Demo.css'

const SOURCE = 'https://github.com/BandaruBharadwaj/code-royale'

const DAY = new Intl.DateTimeFormat('en', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })

/** Nobody should type a password into a page that cannot use it. */
const FORMS = ['/login', '/register', '/account']

/** The whole website, with a line that says what this is. */
export default function Demo({ playback, recordedAt }) {
  const { pathname } = useLocation()

  return (
    <>
      <DemoBar playback={playback} recordedAt={recordedAt} isStart={pathname === '/'} />
      {FORMS.includes(pathname) ? <NoAccounts /> : <App />}
    </>
  )
}

function DemoBar({ playback, recordedAt, isStart }) {
  const { isRunning, speed } = useSyncExternalStore(playback.listen, playback.get)

  return (
    <aside className="demo-bar" aria-label="About this demo">
      <p>
        <strong>Recorded demo.</strong>{' '}
        {isRunning ? (
          <span>{speed > 1 ? `Playing ${speed} times faster` : 'Playing at real speed'}</span>
        ) : (
          <span className="demo-bar__more">
            {isStart
              ? 'Watch a real battle in less than a minute, without an account.'
              : `Real answers of the real server from ${DAY.format(new Date(recordedAt))}.`}
          </span>
        )}
      </p>
      {isRunning && (
        <button type="button" onClick={playback.finish}>
          Skip to the result
        </button>
      )}
      <a href={SOURCE}>Code on GitHub</a>
    </aside>
  )
}

function NoAccounts() {
  return (
    <main className="sign-in wrap">
      <Brand />
      <div className="sign-in__panel">
        <h1>No account needed</h1>
        <p className="sign-in__intro">
          This demo is a recording, so nobody can sign in here. You see it with the eyes of a guest who has played one
          battle against the computer.
        </p>
        <Link className="button" to="/arena">
          Look around
        </Link>
      </div>
    </main>
  )
}
