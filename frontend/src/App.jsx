import { Route, Routes } from 'react-router'

import MemberLayout from './components/MemberLayout.jsx'
import QuestionForm from './components/QuestionForm.jsx'
import { useScrollToTop } from './components/useScrollToTop.js'
import AchievementsPage from './pages/AchievementsPage.jsx'
import AdminQuestionPage from './pages/AdminQuestionPage.jsx'
import AdminQuestionsPage from './pages/AdminQuestionsPage.jsx'
import ArenaPage from './pages/ArenaPage.jsx'
import BattlePage from './pages/BattlePage.jsx'
import FindMatchPage from './pages/FindMatchPage.jsx'
import KeepProgressPage from './pages/KeepProgressPage.jsx'
import LandingPage from './pages/LandingPage.jsx'
import LeaderboardPage from './pages/LeaderboardPage.jsx'
import LobbyPage from './pages/LobbyPage.jsx'
import LoginPage from './pages/LoginPage.jsx'
import NotFoundPage from './pages/NotFoundPage.jsx'
import PlayerPage from './pages/PlayerPage.jsx'
import PracticePage from './pages/PracticePage.jsx'
import QuestionPage from './pages/QuestionPage.jsx'
import RegisterPage from './pages/RegisterPage.jsx'
import ReplayPage from './pages/ReplayPage.jsx'
import { AdminsOnly, MembersOnly, VisitorsOnly } from './session/Gates.jsx'
import SessionProvider from './session/SessionProvider.jsx'

export default function App() {
  useScrollToTop()

  return (
    <SessionProvider>
      <Routes>
        <Route path="/" element={<LandingPage />} />
        <Route element={<VisitorsOnly />}>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
        </Route>
        <Route element={<MembersOnly />}>
          {/* Without the menu, because a battle needs the whole window */}
          <Route path="/battle/:id" element={<BattlePage />} />
          <Route element={<MemberLayout />}>
            <Route path="/account" element={<KeepProgressPage />} />
            <Route path="/achievements" element={<AchievementsPage />} />
            <Route path="/arena" element={<ArenaPage />} />
            <Route path="/battle/:id/replay" element={<ReplayPage />} />
            <Route path="/battle/find" element={<FindMatchPage />} />
            <Route path="/battle/lobby/:code" element={<LobbyPage />} />
            <Route path="/leaderboard" element={<LeaderboardPage />} />
            <Route path="/players/:username" element={<PlayerPage />} />
            <Route path="/practice" element={<PracticePage />} />
            <Route path="/practice/:slug" element={<QuestionPage />} />
          </Route>
          <Route element={<AdminsOnly />}>
            <Route element={<MemberLayout />}>
              <Route path="/admin" element={<AdminQuestionsPage />} />
              <Route path="/admin/questions/new" element={<QuestionForm />} />
              <Route path="/admin/questions/:id" element={<AdminQuestionPage />} />
            </Route>
          </Route>
        </Route>
        <Route path="*" element={<NotFoundPage />} />
      </Routes>
    </SessionProvider>
  )
}
