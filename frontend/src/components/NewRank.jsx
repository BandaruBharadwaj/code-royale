import { useEffect, useRef } from 'react'

import { useProgress } from '../progress/progress.js'
import { RANKS } from './progressLabels.js'
import RankBadge from './RankBadge.jsx'
import './NewRank.css'

/** Fills the window when the player has just reached a new rank. Pages where it would disturb leave it out. */
export default function NewRank() {
  const { newRank, closeNewRank } = useProgress()

  return newRank && <Celebration rank={newRank} onClose={closeNewRank} />
}

function Celebration({ rank, onClose }) {
  const dialog = useRef(null)

  // A modal dialog keeps the keyboard inside, closes with Escape and gives the focus back
  useEffect(() => dialog.current.showModal(), [])

  return (
    <dialog className="new-rank" ref={dialog} aria-labelledby="new-rank" onClose={onClose}>
      <RankBadge rank={rank} size="large" />
      <p>New rank</p>
      <h2 id="new-rank">{RANKS[rank]}</h2>
      <button className="button" type="button" onClick={() => dialog.current.close()}>
        Continue
      </button>
    </dialog>
  )
}
