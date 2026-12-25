import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, errorText } from '../api'
import { ScorecardView, Stars, type FeedbackSummary, type Scorecard } from './ScorecardView'
import '../nx.css'

type Goal = {
  id: number
  title: string
  description: string | null
  targetDate: string | null
  progress: number
  status: string
}
type Review = { id: number; reviewPeriod: string; rating: number; goals: string | null; comments: string | null }
type Colleague = { id: number; name: string; jobTitle: string; department: string }
type Given = { id: number; subjectName: string; relationship: string; rating: number; comments: string }

export default function MyPerformance({ employeeId }: { employeeId: number }) {
  const [card, setCard] = useState<Scorecard | null>(null)
  const [summary, setSummary] = useState<FeedbackSummary | null>(null)
  const [goals, setGoals] = useState<Goal[]>([])
  const [reviews, setReviews] = useState<Review[]>([])
  const [colleagues, setColleagues] = useState<Colleague[]>([])
  const [given, setGiven] = useState<Given[]>([])
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  const [subject, setSubject] = useState('')
  const [rating, setRating] = useState(4)
  const [comments, setComments] = useState('')

  const load = useCallback(async () => {
    try {
      setError('')
      const [c, g, r, col, gv, sum] = await Promise.all([
        api<Scorecard>('/api/me/scorecard'),
        api<Goal[]>('/api/me/goals'),
        api<Review[]>('/api/me/reviews'),
        api<Colleague[]>('/api/me/colleagues'),
        api<Given[]>('/api/feedback/given'),
        api<FeedbackSummary>(`/api/feedback/summary/${employeeId}`),
      ])
      setCard(c)
      setGoals(g)
      setReviews(r)
      setColleagues(col)
      setGiven(gv)
      setSummary(sum)
    } catch (err) {
      setError(errorText(err, 'Could not load performance data.'))
    }
  }, [employeeId])

  useEffect(() => {
    void load()
  }, [load])

  async function setProgress(goal: Goal, progress: number) {
    try {
      const saved = await api<Goal>(`/api/me/goals/${goal.id}`, {
        method: 'PATCH',
        body: JSON.stringify({ progress }),
      })
      setGoals((list) => list.map((g) => (g.id === saved.id ? saved : g)))
      setCard(await api<Scorecard>('/api/me/scorecard'))
    } catch (err) {
      setError(errorText(err))
    }
  }

  async function submitFeedback(event: FormEvent) {
    event.preventDefault()
    setNotice('')
    try {
      setError('')
      await api('/api/feedback', {
        method: 'POST',
        body: JSON.stringify({ subjectEmployeeId: Number(subject), rating, comments }),
      })
      setNotice('Feedback sent. Your name is not shown to the person.')
      setComments('')
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  return (
    <section className="nx-page">
      <h2>My performance</h2>
      <p className="nx-sub">Your scorecard, goals and 360-degree feedback.</p>
      {error && <p className="nx-error" role="alert">{error}</p>}
      {card && <ScorecardView card={card} feedback={summary} />}

      <div className="nx-section">
        <h3>My goals</h3>
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead><tr><th>Goal</th><th>Target date</th><th>Status</th><th>Progress</th></tr></thead>
            <tbody>
              {goals.length === 0 && <tr><td colSpan={4} className="nx-muted">No goals assigned yet.</td></tr>}
              {goals.map((g) => (
                <tr key={g.id}>
                  <td><strong>{g.title}</strong><div className="nx-muted">{g.description}</div></td>
                  <td>{g.targetDate ?? '–'}</td>
                  <td><span className={`nx-badge ${g.status}`}>{g.status.replace('_', ' ')}</span></td>
                  <td style={{ minWidth: 170 }}>
                    <input
                      type="range"
                      min={0}
                      max={100}
                      step={5}
                      value={g.progress}
                      aria-label={`Progress for ${g.title}`}
                      onChange={(e) => setGoals((list) => list.map((x) => (x.id === g.id ? { ...x, progress: Number(e.target.value) } : x)))}
                      onMouseUp={(e) => void setProgress(g, Number((e.target as HTMLInputElement).value))}
                      onTouchEnd={(e) => void setProgress(g, Number((e.target as HTMLInputElement).value))}
                      onKeyUp={(e) => void setProgress(g, Number((e.target as HTMLInputElement).value))}
                    />
                    {' '}{g.progress}%
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="nx-section">
        <h3>Give 360 feedback</h3>
        <p className="nx-sub">Rate a colleague (or yourself). Reviewers stay anonymous.</p>
        {notice && <p className="nx-notice" role="status">{notice}</p>}
        <form className="nx-form" onSubmit={submitFeedback}>
          <label>
            Colleague
            <select className="nx-select" required value={subject} onChange={(e) => setSubject(e.target.value)}>
              <option value="">Choose…</option>
              <option value={employeeId}>Myself (self review)</option>
              {colleagues.map((c) => (
                <option key={c.id} value={c.id}>{c.name} – {c.jobTitle}</option>
              ))}
            </select>
          </label>
          <label>
            Rating
            <select className="nx-select" value={rating} onChange={(e) => setRating(Number(e.target.value))}>
              {[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n} – {'★'.repeat(n)}</option>)}
            </select>
          </label>
          <label style={{ gridColumn: '1 / -1' }}>
            Comments (optional)
            <textarea className="nx-textarea" maxLength={1000} value={comments} onChange={(e) => setComments(e.target.value)} />
          </label>
          <div><button className="nx-btn" type="submit">Send feedback</button></div>
        </form>

        {given.length > 0 && (
          <div className="nx-table-wrap">
            <table className="nx-table">
              <thead><tr><th>For</th><th>As</th><th>Rating</th><th>Comments</th></tr></thead>
              <tbody>
                {given.map((g) => (
                  <tr key={g.id}>
                    <td>{g.subjectName}</td>
                    <td>{g.relationship.replace('_', ' ').toLowerCase()}</td>
                    <td><Stars value={g.rating} /></td>
                    <td>{g.comments}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {summary && summary.comments.length > 0 && (
        <div className="nx-section">
          <h3>Feedback about me</h3>
          <div className="nx-table-wrap">
            <table className="nx-table">
              <thead><tr><th>From</th><th>Rating</th><th>Comment</th></tr></thead>
              <tbody>
                {summary.comments.map((c, i) => (
                  <tr key={i}>
                    <td>{c.relationship.replace('_', ' ').toLowerCase()}</td>
                    <td><Stars value={c.rating} /></td>
                    <td>{c.comments}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <div className="nx-section">
        <h3>Performance reviews</h3>
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead><tr><th>Period</th><th>Rating</th><th>Goals</th><th>Comments</th></tr></thead>
            <tbody>
              {reviews.length === 0 && <tr><td colSpan={4} className="nx-muted">No reviews yet.</td></tr>}
              {reviews.map((r) => (
                <tr key={r.id}>
                  <td>{r.reviewPeriod}</td>
                  <td><Stars value={r.rating} /></td>
                  <td>{r.goals}</td>
                  <td>{r.comments}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  )
}
