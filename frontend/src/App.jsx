import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './context/AuthContext'
import AuthPage from './pages/AuthPage'
import GuestWorkspace from './pages/GuestWorkspace'
import Workspace from './pages/Workspace'

export default function App() {
  const { user, isGuest, loading } = useAuth()
  if (loading) return <div className="boot-screen"><div className="brand-mark">;)</div><span>Getting things ready…</span></div>
  return <Routes>
    <Route path="/login" element={user || isGuest ? <Navigate to="/" replace /> : <AuthPage />} />
    <Route path="/register" element={user || isGuest ? <Navigate to="/" replace /> : <AuthPage mode="register" />} />
    <Route path="/*" element={user ? <Workspace /> : isGuest ? <GuestWorkspace /> : <Navigate to="/login" replace />} />
  </Routes>
}
