import { useRef, useState } from 'react'

import Field from './Field.jsx'
import './InviteLink.css'

/** The link to send to a friend. */
export default function InviteLink({ code }) {
  const [copied, setCopied] = useState(false)
  const box = useRef(null)
  const link = `${window.location.origin}/battle/lobby/${code}`

  async function copy() {
    try {
      await navigator.clipboard.writeText(link)
      setCopied(true)
    } catch {
      // The browser does not allow it, so the player copies the selected text by hand
      box.current.querySelector('input').select()
    }
  }

  return (
    <div className="invite" ref={box}>
      <Field
        label="Send this link to your friend"
        hint="Your friend needs an account and can create one on the way."
        value={link}
        readOnly
        onFocus={(event) => event.target.select()}
      />
      <button className="button" type="button" onClick={copy}>
        {copied ? 'Copied' : 'Copy link'}
      </button>
      <span className="invite__status" role="status">
        {copied && 'The link is copied.'}
      </span>
    </div>
  )
}
