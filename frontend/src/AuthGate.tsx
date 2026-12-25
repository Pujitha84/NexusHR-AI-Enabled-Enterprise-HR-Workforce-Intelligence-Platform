
import { useEffect, useState } from 'react'
import App from './App'
import Portal from './portal/Portal'
import { applyTheme, getTheme, type Theme } from './darkMode'
import './dark.css'
import Login from './Login'
import ChangePassword from './ChangePassword'
import { getCurrentUser, login, logout, type AuthUser } from './auth'

export default function AuthGate() {
  const [user, setUser] = useState<AuthUser | null>(null)
  const [checking, setChecking] = useState(true)
  const [error, setError] = useState('')
  const [changingPassword, setChangingPassword] = useState(false)
  const [passwordChanged, setPasswordChanged] = useState(false)
  const [theme, setTheme] = useState<Theme>(getTheme)

  function toggleTheme() {
    const next: Theme = theme === 'dark' ? 'light' : 'dark'
    applyTheme(next)
    setTheme(next)
  }

  useEffect(() => {
    let active = true

    getCurrentUser()
      .then((currentUser) => {
        if (active) setUser(currentUser)
      })
      .catch(() => {
        if (active) setError('Could not connect to the server. Please try again.')
      })
      .finally(() => {
        if (active) setChecking(false)
      })

    return () => {
      active = false
    }
  }, [])

  async function handleLogin(email: string, password: string) {
    const loggedInUser = await login(email, password)
    setUser(loggedInUser)
  }

  async function handleLogout() {
    try {
      await logout()
      setUser(null)
      setChangingPassword(false)
      setPasswordChanged(false)
      setError('')
    } catch {
      setError('Logout failed. Please try again.')
    }
  }

  if (checking) {
    return (
      <main className="login-page">
        <section className="login-card">
          <div className="login-brand">
            <div className="login-logo">N</div>
            <span>NexusHR</span>
          </div>
          <p className="login-description">Checking your secure session…</p>
        </section>
      </main>
    )
  }

  if (!user) {
    return (
      <>
        {error && (
          <p role="alert" style={{ textAlign: 'center', color: '#b42318' }}>
            {error}
          </p>
        )}
        <Login onLogin={handleLogin} />
      </>
    )
  }

  if (user.mustChangePassword || changingPassword) {
    const required = Boolean(user.mustChangePassword)
    return (
      <ChangePassword
        required={required}
        onDone={(updated) => {
          setUser(updated)
          setChangingPassword(false)
          setPasswordChanged(true)
        }}
        onCancel={() => (required ? void handleLogout() : setChangingPassword(false))}
      />
    )
  }

  return (
    <>
      <header
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          justifyContent: 'flex-end',
          alignItems: 'center',
          gap: 14,
          padding: '10px 20px',
          background: '#fff',
          borderBottom: '1px solid #e8ecf4',
          color: '#182338',
          fontSize: 13,
        }}
      >
        <span>{user.email} · {user.role}</span>
        <button
          type="button"
          className="theme-toggle"
          onClick={toggleTheme}
          aria-label={theme === 'dark' ? 'Switch to light mode' : 'Switch to dark mode'}
        >
          {theme === 'dark' ? '☀ Light' : '☾ Dark'}
        </button>
        <button
          type="button"
          className="theme-toggle"
          onClick={() => {
            setPasswordChanged(false)
            setChangingPassword(true)
          }}
        >
          Change password
        </button>
        <button
          type="button"
          onClick={handleLogout}
          style={{
            padding: '8px 13px',
            border: '1px solid #dfe4ee',
            borderRadius: 8,
            background: '#fff',
            cursor: 'pointer',
          }}
        >
          Sign out
        </button>
      </header>
      {error && (
        <p role="alert" style={{ padding: '0 20px', color: '#b42318' }}>
          {error}
        </p>
      )}
      {passwordChanged && (
        <p role="status" style={{ margin: 0, padding: '10px 20px', color: '#14633a' }}>
          Your password was changed.
        </p>
      )}
      {user.role === 'HR' ? <App /> : <Portal user={user} />}
    </>
  )
}
