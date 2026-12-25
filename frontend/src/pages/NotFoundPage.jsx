import { Link } from 'react-router'

import Brand from '../components/Brand.jsx'
import './NotFoundPage.css'

export default function NotFoundPage() {
  return (
    <main className="not-found wrap">
      <Brand />
      <h1>There is no page here</h1>
      <p>The address may be mistyped, or the page may not be built yet.</p>
      <Link className="button" to="/">
        Go to the start page
      </Link>
    </main>
  )
}
