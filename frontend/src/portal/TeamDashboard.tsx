import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, errorText } from '../api'
import '../nx.css'

type Member = {
  id: number
  name: string
  jobTitle: string
  status: string
  today: string
  checkIn: string | null
  averageRating: number | null
  trend: string
  goalProgress: number
  engagementScore: number | null
  engagementLevel: string
  riskScore: number | null
  riskLevel: string
}

type Pending = {
  id: number
  employeeId: number
  employeeName: string
  startDate: string
  endDate: string
  reason: string | null
}

type Dashboard = {
  department: string
  teamSize: number
  presentToday: number
  onLeaveToday: number
  notMarkedToday: number
  teamAverageRating: number | null
  teamEngagement: number | null
  atRisk: number
  members: Member[]
  pendingLeaves: Pending[]
}

export default function TeamDashboard() {
  const [data, setData] = useState<Dashboard | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const [goalFor, setGoalFor] = useState('')
  const [goalTitle, setGoalTitle] = useState('')
  const [goalDate, setGoalDate] = useState('')

  const [reviewFor, setReviewFor] = useState('')
  const [period, setPeriod] = useState('')
  const [rating, setRating] = useState(4)
  const [comments, setComments] = useState('')

  const load = useCallback(async () => {
    try {
      setError('')
      setData(await api<Dashboard>('/api/manager/dashboard'))
    } catch (err) {
      setError(errorText(err, 'Could not load the team dashboard.'))
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function decide(id: number, status: 'APPROVED' | 'REJECTED') {
    try {
      setNotice('')
      await api(`/api/manager/leaves/${id}/decision?status=${status}`, { method: 'PATCH' })
      setNotice(`Leave request ${status.toLowerCase()}.`)
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  async function addGoal(event: FormEvent) {
    event.preventDefault()
    try {
      setNotice('')
      setError('')
      await api('/api/manager/goals', {
        method: 'POST',
        body: JSON.stringify({ employeeId: Number(goalFor), title: goalTitle, targetDate: goalDate || null }),
      })
      setNotice('Goal assigned.')
      setGoalTitle('')
      setGoalDate('')
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  async function addReview(event: FormEvent) {
    event.preventDefault()
    try {
      setNotice('')
      setError('')
      await api('/api/manager/reviews', {
        method: 'POST',
        body: JSON.stringify({ employeeId: Number(reviewFor), reviewPeriod: period, rating, comments }),
      })
      setNotice('Review added.')
      setPeriod('')
      setComments('')
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  if (!data) {
    return (
      <section className="nx-page">
        {error ? <p className="nx-error" role="alert">{error}</p> : <p>Loading…</p>}
      </section>
    )
  }

  return (
    <section className="nx-page">
      <h2>Team dashboard · {data.department}</h2>
      <p className="nx-sub">Your team is everyone in your department.</p>
      {error && <p className="nx-error" role="alert">{error}</p>}
      {notice && <p className="nx-notice" role="status">{notice}</p>}

      <div className="nx-grid">
        <div className="nx-card"><div className="nx-label">Team size</div><div className="nx-stat">{data.teamSize}</div></div>
        <div className="nx-card">
          <div className="nx-label">Today</div>
          <div className="nx-stat">{data.presentToday} <small>present</small></div>
          <p className="nx-muted">{data.onLeaveToday} on leave · {data.notMarkedToday} not marked</p>
        </div>
        <div className="nx-card"><div className="nx-label">Avg rating</div><div className="nx-stat">{data.teamAverageRating ?? '–'}</div></div>
        <div className="nx-card"><div className="nx-label">Avg engagement</div><div className="nx-stat">{data.teamEngagement ?? '–'}</div></div>
        <div className="nx-card"><div className="nx-label">Attrition watch</div><div className="nx-stat">{data.atRisk} <small>at risk</small></div></div>
      </div>

      <div className="nx-section">
        <h3>Leave requests waiting for you</h3>
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead><tr><th>Employee</th><th>Dates</th><th>Reason</th><th /></tr></thead>
            <tbody>
              {data.pendingLeaves.length === 0 && <tr><td colSpan={4} className="nx-muted">Nothing pending.</td></tr>}
              {data.pendingLeaves.map((l) => (
                <tr key={l.id}>
                  <td>{l.employeeName}</td>
                  <td>{l.startDate} to {l.endDate}</td>
                  <td>{l.reason}</td>
                  <td className="nx-row">
                    <button className="nx-btn small" type="button" onClick={() => decide(l.id, 'APPROVED')}>Approve</button>
                    <button className="nx-btn danger small" type="button" onClick={() => decide(l.id, 'REJECTED')}>Reject</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="nx-section">
        <h3>Team overview</h3>
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead>
              <tr><th>Name</th><th>Today</th><th>Rating</th><th>Goals</th><th>Engagement</th><th>Attrition risk</th></tr>
            </thead>
            <tbody>
              {data.members.map((m) => (
                <tr key={m.id}>
                  <td><strong>{m.name}</strong><div className="nx-muted">{m.jobTitle}</div></td>
                  <td>
                    <span className={`nx-badge ${m.today}`}>{m.today.replace('_', ' ')}</span>
                    {m.checkIn && <div className="nx-muted">in {m.checkIn.slice(0, 5)}</div>}
                  </td>
                  <td>{m.averageRating ?? '–'} <span className={`nx-badge ${m.trend}`}>{m.trend.replace('_', ' ')}</span></td>
                  <td><div className="nx-bar"><span style={{ width: `${m.goalProgress}%` }} /></div></td>
                  <td>{m.engagementScore ?? '–'} <span className={`nx-badge ${m.engagementLevel}`}>{m.engagementLevel}</span></td>
                  <td><span className={`nx-badge risk-${m.riskLevel}`}>{m.riskLevel}</span></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="nx-section">
        <h3>Assign a goal</h3>
        <form className="nx-form" onSubmit={addGoal}>
          <label>
            Team member
            <select className="nx-select" required value={goalFor} onChange={(e) => setGoalFor(e.target.value)}>
              <option value="">Choose…</option>
              {data.members.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
            </select>
          </label>
          <label>
            Goal title
            <input className="nx-input" required maxLength={150} value={goalTitle} onChange={(e) => setGoalTitle(e.target.value)} />
          </label>
          <label>
            Target date
            <input className="nx-input" type="date" value={goalDate} onChange={(e) => setGoalDate(e.target.value)} />
          </label>
          <div><button className="nx-btn" type="submit">Assign goal</button></div>
        </form>
      </div>

      <div className="nx-section">
        <h3>Add a performance review</h3>
        <form className="nx-form" onSubmit={addReview}>
          <label>
            Team member
            <select className="nx-select" required value={reviewFor} onChange={(e) => setReviewFor(e.target.value)}>
              <option value="">Choose…</option>
              {data.members.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
            </select>
          </label>
          <label>
            Review period
            <input className="nx-input" required placeholder="2026 Q4" maxLength={100} value={period} onChange={(e) => setPeriod(e.target.value)} />
          </label>
          <label>
            Rating
            <select className="nx-select" value={rating} onChange={(e) => setRating(Number(e.target.value))}>
              {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n}</option>)}
            </select>
          </label>
          <label style={{ gridColumn: '1 / -1' }}>
            Comments
            <textarea className="nx-textarea" maxLength={1000} value={comments} onChange={(e) => setComments(e.target.value)} />
          </label>
          <div><button className="nx-btn" type="submit">Save review</button></div>
        </form>
      </div>
    </section>
  )
}
