import { createContext, useContext, useEffect, useState } from 'react'
import { authApi, setUnauthorizedHandler } from '../services/api'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [isGuest, setIsGuest] = useState(false)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    setUnauthorizedHandler(() => setUser(null))
    return () => setUnauthorizedHandler(null)
  }, [])

  useEffect(() => {
    let active = true
    localStorage.removeItem('fraudgpt_token')
    localStorage.removeItem('fraudgpt_user')
    authApi.csrf()
      .then(() => authApi.me())
      .then(({ data }) => {
        if (active) setUser(data.user ?? data)
      })
      .catch(() => {
        if (active) setUser(null)
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
    }
  }, [])

  const login = async (email, password) => {
    await authApi.csrf()
    const { data } = await authApi.login({ email, password })
    setIsGuest(false)
    setUser({ id: data.id, name: data.name, email: data.email })
  }

  const register = async (name, email, password) => {
    await authApi.csrf()
    await authApi.register({ name, email, password })
    await login(email, password)
  }

  const enterGuestMode = () => {
    setUser(null)
    setIsGuest(true)
  }

  const exitGuestMode = () => {
    window.speechSynthesis?.cancel()
    setIsGuest(false)
  }

  const logout = async () => {
    try {
      await authApi.csrf()
      await authApi.logout()
    } finally {
      setUser(null)
      setIsGuest(false)
    }
  }

  return (
    <AuthContext.Provider value={{ user, isGuest, loading, login, register, enterGuestMode, exitGuestMode, logout }}>
      {children}
    </AuthContext.Provider>
  )
}

export const useAuth = () => useContext(AuthContext)
