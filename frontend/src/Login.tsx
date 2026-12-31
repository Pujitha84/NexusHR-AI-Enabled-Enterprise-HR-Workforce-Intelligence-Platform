import { useEffect, useState, type FormEvent } from 'react'
import ForgotPassword from './ForgotPassword'
import './Login.css'

type LoginProps = {
  onLogin: (email: string, password: string) => Promise<void>
}

type DemoAccount = { role: string; label: string; email: string; password: string }

export default function Login({ onLogin }: LoginProps) {
  const [demoAccounts, setDemoAccounts] = useState<DemoAccount[]>([])
  const [forgot, setForgot] = useState(false)
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  // Demo deployments list ready-made logins (the server returns nothing otherwise)
  useEffect(() => {
    fetch('/api/auth/demo')
      .then((response) => (response.ok ? response.json() : null))
      .then((data) => {
        if (data?.enabled && Array.isArray(data.accounts)) setDemoAccounts(data.accounts)
      })
      .catch(() => undefined)
  }, [])

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setLoading(true)
    setError('')

    try {
      await onLogin(email, password)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed.')
    } finally {
      setLoading(false)
    }
  }

  if (forgot) {
    return <ForgotPassword onBack={() => setForgot(false)} />
  }

  return (
    <main className="login-page">
      <section className="login-card">
        <div className="login-brand">
          <div className="login-logo">N</div>
          <span>NexusHR</span>
        </div>

        <p className="login-eyebrow">WORKFORCE INTELLIGENCE</p>
        <h1>Welcome back</h1>
        <p className="login-description">
          Sign in to your workspace to continue.
        </p>

        <form onSubmit={handleSubmit}>
          <label htmlFor="login-email">Work email</label>
          <input
            id="login-email"
            type="email"
            autoComplete="username"
            placeholder="you@company.com"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            required
          />

          <label htmlFor="login-password">Password</label>
          <input
            id="login-password"
            type="password"
            autoComplete="current-password"
            placeholder="Enter your password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            required
          />

          <button
            type="button"
            onClick={() => setForgot(true)}
            style={{
              background: 'none',
              border: 0,
              padding: 0,
              color: 'inherit',
              textDecoration: 'underline',
              cursor: 'pointer',
              fontSize: 13,
              textAlign: 'left',
            }}
          >
            Forgot password?
          </button>

          {error && <p className="login-error" role="alert">{error}</p>}

          <button type="submit" disabled={loading}>
            {loading ? 'Signing in…' : 'Sign in'}
          </button>
        </form>

        {demoAccounts.length > 0 && (
          <div className="login-demo" style={{ marginTop: 16, fontSize: 13 }}>
            <strong>Demo accounts</strong> (click to fill in)
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginTop: 8 }}>
              {demoAccounts.map((account) => (
                <button
                  key={account.role}
                  type="button"
                  style={{
                    padding: '6px 10px',
                    borderRadius: 8,
                    border: '1px solid #e3d3e3',
                    background: '#fff',
                    cursor: 'pointer',
                  }}
                  onClick={() => {
                    setEmail(account.email)
                    setPassword(account.password)
                  }}
                >
                  {account.label}
                </button>
              ))}
            </div>
          </div>
        )}

        <p className="login-footer">
          Secure access to your HR workspace
        </p>
      </section>
    </main>
  )
}