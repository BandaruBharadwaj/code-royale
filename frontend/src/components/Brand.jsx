import { Link } from 'react-router'

import './Brand.css'

export default function Brand() {
  return (
    <Link className="brand" to="/">
      <svg className="brand__mark" viewBox="0 0 32 32" aria-hidden="true">
        <path d="M3 8l7 7 6-10v21H3z" fill="var(--you)" />
        <path d="M29 8l-7 7-6-10v21h13z" fill="var(--rival)" />
      </svg>
      Code Royale
    </Link>
  )
}
