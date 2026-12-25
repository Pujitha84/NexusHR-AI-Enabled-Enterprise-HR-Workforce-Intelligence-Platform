import { useState, type FormEvent } from 'react'
import { api, errorText } from './api'
import type { AuthUser } from './auth'
import './Login.css'

type Props = {
  /** Signed in with a temporary password, so this step cannot be skipped. */
  required: boolean
  onDone: (user: AuthUser) => void
  onCancel: () => void
}

export default function ChangePassword({ required, onDone, onCancel }: Props) {
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [repeat, setRepeat] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (next !== repeat) {
      setError('The new passwords do not match.')
      return
    }
    setSaving(true)
    setError('')
    try {
      onDone(
        await api<AuthUser>('/api/auth/password', {
          method: 'POST',
          body: JSON.stringify({ currentPassword: current, newPassword: next }),
        }),
      )
    } catch (err) {
      setError(errorText(err, 'Could not change the password.'))
      setSaving(false)
    }
  }

  return (
    <main className="login-page">
      <section className="login-card">
        <div className="login-brand">
          <div className="login-logo">N</div>
          <span>NexusHR</span>
        </div>

        <h1>{required ? 'Choose your password' : 'Change password'}</h1>
        <p className="login-description">
          {required
            ? 'You signed in with a temporary password. Replace it with your own to continue.'
            : 'Your other devices will be signed out.'}
        </p>

        <form onSubmit={handleSubmit}>
          <label htmlFor="current-password">
            {required ? 'Temporary password' : 'Current password'}
          </label>
          <input
            id="current-password"
            type="password"
            autoComplete="current-password"
            value={current}
            onChange={(event) => setCurrent(event.target.value)}
            required
          />

          <label htmlFor="new-password">New password (at least 8 characters)</label>
          <input
            id="new-password"
            type="password"
            autoComplete="new-password"
            minLength={8}
            value={next}
            onChange={(event) => setNext(event.target.value)}
            required
          />

          <label htmlFor="repeat-password">New password again</label>
          <input
            id="repeat-password"
            type="password"
            autoComplete="new-password"
            value={repeat}
            onChange={(event) => setRepeat(event.target.value)}
            required
          />

          {error && <p className="login-error" role="alert">{error}</p>}

          <button type="submit" disabled={saving}>
            {saving ? 'Saving…' : 'Save password'}
          </button>
        </form>

        <p className="login-footer">
          <button type="button" className="login-link" onClick={onCancel}>
            {required ? 'Sign out' : 'Cancel'}
          </button>
        </p>
      </section>
    </main>
  )
}
