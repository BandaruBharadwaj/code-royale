import { Route, Routes } from 'react-router'

import MemberLayout from './components/MemberLayout.jsx'
import ArenaPage from './pages/ArenaPage.jsx'
import LandingPage from './pages/LandingPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import NotFoundPage from './pages/NotFoundPage.jsx'
import PlayerPage from './pages/PlayerPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import { GuestsOnly, MembersOnly } from './session/Gates.jsx'
import SessionProvider from './session/SessionProvider.jsx'

export default function App() {
  return (
    <SessionProvider>
      <Routes>
        <Route path="/" element={<LandingPage />} />
        <Route element={<GuestsOnly />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
        </Route>
        <Route element={<MembersOnly />}>
          <Route element={<MemberLayout />}>
            <Route path="/arena" element={<ArenaPage />} />
            <Route path="/players/:username" element={<PlayerPage />} />
          </Route>
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </SessionProvider>
  )
}
