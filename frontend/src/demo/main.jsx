/** Starts the website for GitHub Pages. Only the network is replaced: everything else is the real website. */
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'

import '../styles/all.js'
import { startDemo } from './startDemo.js'
import Demo from './Demo.jsx'

const HOME = import.meta.env.BASE_URL

const { playback, recordedAt } = startDemo({ isStartPage: () => location.pathname === HOME })

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter basename={HOME}>
      <Demo playback={playback} recordedAt={recordedAt} />
    </BrowserRouter>
  </StrictMode>,
)
