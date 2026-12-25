import { useCallback, useEffect, useState } from 'react'
import { api, errorText } from '../api'
import '../nx.css'

type Balance = {
  year: number
  entitlement: number
  approvedDays: number
  pendingDays: number
  remaining: number
}

type Today = { status: string; checkIn: string | null; checkOut: string | null; source: string | null }

type Profile = {
  name: string
  email: string
  role: string
  department: string
  jobTitle: string
  status: string
  joiningDate: string
  leaveBalance: Balance
  today: Today | null
}

type Summary = { month: string; presentDays: number; absentDays: number; leaveDays: number }

type Scan = { matched: boolean; confidence: number; deviceId: string; action: string }

export default function MyDashboard() {
  const [profile, setProfile] = useState<Profile | null>(null)
  const [summary, setSummary] = useState<Summary | null>(null)
  const [scan, setScan] = useState<Scan | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const load = useCallback(async () => {
    try {
      setError('')
      const [p, s] = await Promise.all([
        api<Profile>('/api/me/profile'),
        api<Summary>('/api/me/attendance'),
      ])
      setProfile(p)
      setSummary(s)
    } catch (err) {
      setError(errorText(err, 'Could not load your dashboard.'))
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function punch(action: 'check-in' | 'check-out') {
    setBusy(true)
    setError('')
    try {
      setScan(await api<Scan>(`/api/me/attendance/${action}`, { method: 'POST' }))
      await load()
    } catch (err) {
      setError(errorText(err))
    } finally {
      setBusy(false)
    }
  }

  if (!profile) {
    return (
      <section className="nx-page">
        {error ? <p className="nx-error" role="alert">{error}</p> : <p>Loading…</p>}
      </section>
    )
  }

  const today = profile.today
  const checkedIn = Boolean(today?.checkIn)
  const checkedOut = Boolean(today?.checkOut)
  const balance = profile.leaveBalance

  return (
    <section className="nx-page">
      <h2>Hello, {profile.name.split(' ')[0]}</h2>
      <p className="nx-sub">
        {profile.jobTitle} · {profile.department} · joined {profile.joiningDate}
      </p>

      {error && <p className="nx-error" role="alert">{error}</p>}

      <div className="nx-grid">
        <div className="nx-card">
          <div className="nx-label">Today&apos;s attendance</div>
          <div className="nx-stat">
            <span className={`nx-badge ${today?.status ?? 'NOT_MARKED'}`}>
              {today?.status ?? 'NOT MARKED'}
            </span>
          </div>
          <p className="nx-muted">
            {today?.checkIn ? `In ${today.checkIn.slice(0, 5)}` : 'Not checked in'}
            {today?.checkOut ? ` · Out ${today.checkOut.slice(0, 5)}` : ''}
          </p>
          <div className="nx-row">
            <button
              type="button"
              className="nx-btn"
              disabled={busy || checkedIn}
              onClick={() => punch('check-in')}
            >
              Check in
            </button>
            <button
              type="button"
              className="nx-btn ghost"
              disabled={busy || !checkedIn || checkedOut}
              onClick={() => punch('check-out')}
            >
              Check out
            </button>
          </div>
          {scan && (
            <p className="nx-muted" role="status">
              Simulated biometric scan matched ({(scan.confidence * 100).toFixed(1)}% on {scan.deviceId}).
            </p>
          )}
        </div>

        <div className="nx-card">
          <div className="nx-label">Leave balance {balance.year}</div>
          <div className="nx-stat">
            {balance.remaining} <small>of {balance.entitlement} days left</small>
          </div>
          <p className="nx-muted">
            {balance.approvedDays} approved · {balance.pendingDays} pending approval
          </p>
          <div className="nx-bar" aria-hidden="true">
            <span style={{ width: `${Math.min(100, ((balance.approvedDays + balance.pendingDays) / balance.entitlement) * 100)}%` }} />
          </div>
        </div>

        <div className="nx-card">
          <div className="nx-label">This month ({summary?.month})</div>
          <div className="nx-stat">{summary?.presentDays ?? 0} <small>days present</small></div>
          <p className="nx-muted">
            {summary?.absentDays ?? 0} absent · {summary?.leaveDays ?? 0} on leave
          </p>
        </div>
      </div>
    </section>
  )
}
