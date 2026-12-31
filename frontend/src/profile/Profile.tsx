import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, errorText } from '../api'
import '../nx.css'
import './Profile.css'

export type ProfileData = {
  email: string
  role: string
  employeeId: number | null
  displayName: string | null
  phone: string | null
  jobTitle: string | null
  createdAt: string | null
}

type Workspace = {
  headcount: number
  leaveByStatus: Record<string, number>
}

export function initialsOf(profile: Pick<ProfileData, 'displayName' | 'email'> | null) {
  const source = profile?.displayName?.trim() || profile?.email || 'HR'
  const parts = source.split(/[\s@._-]+/).filter(Boolean)
  const letters = parts.length >= 2 ? parts[0][0] + parts[1][0] : source.slice(0, 2)
  return letters.toUpperCase()
}

type Props = {
  /** Called after the details are saved so the top bar can show the new name. */
  onSaved?: (profile: ProfileData) => void
}

export default function Profile({ onSaved }: Props) {
  const [profile, setProfile] = useState<ProfileData | null>(null)
  const [workspace, setWorkspace] = useState<Workspace | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const [name, setName] = useState('')
  const [title, setTitle] = useState('')
  const [phone, setPhone] = useState('')
  const [saving, setSaving] = useState(false)

  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  const [pwError, setPwError] = useState('')
  const [pwNotice, setPwNotice] = useState('')
  const [pwSaving, setPwSaving] = useState(false)

  const fill = useCallback((data: ProfileData) => {
    setProfile(data)
    setName(data.displayName ?? '')
    setTitle(data.jobTitle ?? '')
    setPhone(data.phone ?? '')
  }, [])

  useEffect(() => {
    api<ProfileData>('/api/profile')
      .then(fill)
      .catch((err) => setError(errorText(err, 'Could not load your profile.')))
    api<Workspace>('/api/insights/workforce')
      .then(setWorkspace)
      .catch(() => setWorkspace(null))
  }, [fill])

  async function saveDetails(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    setError('')
    setNotice('')
    try {
      const saved = await api<ProfileData>('/api/profile', {
        method: 'PUT',
        body: JSON.stringify({ displayName: name, jobTitle: title, phone }),
      })
      fill(saved)
      onSaved?.(saved)
      setNotice('Profile saved.')
    } catch (err) {
      setError(errorText(err))
    } finally {
      setSaving(false)
    }
  }

  async function changePassword(event: FormEvent) {
    event.preventDefault()
    setPwError('')
    setPwNotice('')
    if (next !== confirm) {
      setPwError('The new passwords do not match.')
      return
    }
    setPwSaving(true)
    try {
      await api('/api/profile/password', {
        method: 'POST',
        body: JSON.stringify({ currentPassword: current, newPassword: next }),
      })
      setPwNotice('Password changed.')
      setCurrent('')
      setNext('')
      setConfirm('')
    } catch (err) {
      setPwError(errorText(err))
    } finally {
      setPwSaving(false)
    }
  }

  if (!profile) {
    return (
      <section className="nx-page">
        {error ? <p className="nx-error" role="alert">{error}</p> : <p>Loading profile…</p>}
      </section>
    )
  }

  const since = profile.createdAt
    ? new Date(profile.createdAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'long', year: 'numeric' })
    : null

  return (
    <section className="nx-page">
      <h2>My profile</h2>
      <p className="nx-sub">Your own details and sign-in security. App options are under Settings.</p>

      <div className="nx-card prof-hero">
        <div className="prof-avatar" aria-hidden="true">{initialsOf(profile)}</div>
        <div className="prof-hero-text">
          <h3>{profile.displayName || 'HR Administrator'}</h3>
          <p>{profile.jobTitle || 'Human Resources'}</p>
          <div className="nx-row" style={{ marginTop: 8 }}>
            <span className="nx-badge good">{profile.role}</span>
            <span className="nx-muted">{profile.email}</span>
          </div>
        </div>
        <dl className="prof-facts">
          <div><dt>Member since</dt><dd>{since ?? '–'}</dd></div>
          {workspace && (
            <>
              <div><dt>Active employees</dt><dd>{workspace.headcount}</dd></div>
              <div><dt>Leave to review</dt><dd>{workspace.leaveByStatus.PENDING ?? 0}</dd></div>
            </>
          )}
        </dl>
      </div>

      <div className="prof-grid">
        <form className="nx-card" onSubmit={saveDetails}>
          <h4>Personal details</h4>
          {error && <p className="nx-error" role="alert">{error}</p>}
          {notice && <p className="nx-notice" role="status">{notice}</p>}

          <label className="prof-field">
            Full name
            <input className="nx-input" value={name} maxLength={100} placeholder="e.g. Pujitha R"
              onChange={(e) => setName(e.target.value)} />
          </label>
          <label className="prof-field">
            Job title
            <input className="nx-input" value={title} maxLength={100} placeholder="e.g. HR Manager"
              onChange={(e) => setTitle(e.target.value)} />
          </label>
          <label className="prof-field">
            Phone
            <input className="nx-input" value={phone} maxLength={30} inputMode="tel" placeholder="+91 98765 43210"
              onChange={(e) => setPhone(e.target.value)} />
          </label>
          <label className="prof-field">
            Email (your sign-in)
            <input className="nx-input" value={profile.email} readOnly disabled />
          </label>
          <button className="nx-btn" type="submit" disabled={saving}>
            {saving ? 'Saving…' : 'Save details'}
          </button>
        </form>

        <form className="nx-card" onSubmit={changePassword}>
          <h4>Change password</h4>
          {pwError && <p className="nx-error" role="alert">{pwError}</p>}
          {pwNotice && <p className="nx-notice" role="status">{pwNotice}</p>}

          <label className="prof-field">
            Current password
            <input className="nx-input" type="password" autoComplete="current-password" required
              value={current} onChange={(e) => setCurrent(e.target.value)} />
          </label>
          <label className="prof-field">
            New password (8+ characters)
            <input className="nx-input" type="password" autoComplete="new-password" required minLength={8}
              value={next} onChange={(e) => setNext(e.target.value)} />
          </label>
          <label className="prof-field">
            Confirm new password
            <input className="nx-input" type="password" autoComplete="new-password" required minLength={8}
              value={confirm} onChange={(e) => setConfirm(e.target.value)} />
          </label>
          <button className="nx-btn" type="submit" disabled={pwSaving}>
            {pwSaving ? 'Changing…' : 'Change password'}
          </button>
          <p className="nx-muted" style={{ marginTop: 10 }}>
            Forgot it? Sign out and use &ldquo;Forgot password?&rdquo; on the login page.
          </p>
        </form>
      </div>
    </section>
  )
}