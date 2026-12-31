import { useState, type FormEvent } from 'react'
import './Login.css'

async function post(path: string, body: object) {
  const response = await fetch(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  const data = await response.json().catch(() => ({}))
  if (!response.ok) throw new Error(data.message ?? 'Something went wrong.')
  return data as { message: string }
}

export default function ForgotPassword({ onBack }: { onBack: () => void }) {
  const [step, setStep] = useState<'request' | 'reset'>('request')
  const [email, setEmail] = useState('')
  const [code, setCode] = useState('')
  const [password, setPassword] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [done, setDone] = useState(false)

  async function requestCode(event: FormEvent) {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      const data = await post('/api/auth/forgot', { email })
      setMessage(data.message)
      setStep('reset')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed.')
    } finally {
      setLoading(false)
    }
  }

  async function resetPassword(event: FormEvent) {
    event.preventDefault()
    setLoading(true)
    setError('')
    try {
      const data = await post('/api/auth/reset', { token: code, newPassword: password })
      setMessage(data.message)
      setDone(true)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed.')
    } finally {
      setLoading(false)
    }
  }

  return (
    <main className="login-page">
      <section className="login-card">
        <div className="login-brand">
          <div className="login-logo">N</div>
          <span>NexusHR</span>
        </div>
        <h1>Reset password</h1>

        {message && <p className="login-description" role="status">{message}</p>}
        {error && <p className="login-error" role="alert">{error}</p>}

        {done ? (
          <button type="button" onClick={onBack}>Back to sign in</button>
        ) : step === 'request' ? (
          <form onSubmit={requestCode}>
            <label htmlFor="fp-email">Work email</label>
            <input id="fp-email" type="email" required value={email}
              onChange={(e) => setEmail(e.target.value)} />
            <button type="submit" disabled={loading}>
              {loading ? 'Sending…' : 'Send reset code'}
            </button>
          </form>
        ) : (
          <form onSubmit={resetPassword}>
            <label htmlFor="fp-code">Reset code</label>
            <input id="fp-code" required value={code}
              onChange={(e) => setCode(e.target.value)} />
            <label htmlFor="fp-pass">New password (8+ characters)</label>
            <input id="fp-pass" type="password" required minLength={8}
              autoComplete="new-password" value={password}
              onChange={(e) => setPassword(e.target.value)} />
            <button type="submit" disabled={loading}>
              {loading ? 'Saving…' : 'Change password'}
            </button>
          </form>
        )}

        {!done && (
          <p className="login-footer">
            <button type="button" onClick={onBack}
              style={{ background: 'none', border: 0, color: 'inherit', textDecoration: 'underline', cursor: 'pointer' }}>
              Back to sign in
            </button>
          </p>
        )}
      </section>
    </main>
  )
}