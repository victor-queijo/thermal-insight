import { useEffect, useState } from "react"
import LoginPage from "./components/LoginPage"
import Dashboard from "./components/Dashboard"
import { api, getToken, setToken } from "./api"

export default function App() {
  const [user, setUser] = useState(null)
  const [checking, setChecking] = useState(!!getToken())

  useEffect(() => {
    if (!getToken()) return
    api("/auth/me")
      .then(setUser)
      .catch(() => setToken(null))
      .finally(() => setChecking(false))
  }, [])

  useEffect(() => {
    const h = () => setUser(null)
    window.addEventListener("ti-logout", h)
    return () => window.removeEventListener("ti-logout", h)
  }, [])

  const logout = async () => {
    try { await api("/auth/logout", { method: "POST" }) } catch { /* ignora */ }
    setToken(null)
    setUser(null)
  }

  if (checking) return null
  if (!user) return <LoginPage onLogin={setUser} />
  return <Dashboard user={user} onLogout={logout} />
}
