import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, errorText } from '../api'
import { ScorecardView, type FeedbackSummary, type Scorecard } from '../portal/ScorecardView'
import '../nx.css'

type Emp = { id: number; firstName: string; lastName: string; status: string }
type Goal = { id: number; title: string; description: string | null; targetDate: string | null; progress: number; status: string }

export default function GoalsFeedback() {
  const [employees, setEmployees] = useState<Emp[]>([])
  const [selected, setSelected] = useState('')
  const [card, setCard] = useState<Scorecard | null>(null)
  const [summary, setSummary] = useState<FeedbackSummary | null>(null)
  const [goals, setGoals] = useState<Goal[]>([])
  const [error, setError] = useState('')

  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [target, setTarget] = useState('')

  useEffect(() => {
    api<Emp[]>('/api/employees')
      .then((list) => setEmployees(list.filter((e) => e.status !== 'OFFBOARDED')))
      .catch((err) => setError(errorText(err)))
  }, [])

  const load = useCallback(async (id: string) => {
    if (!id) {
      setCard(null)
      setSummary(null)
      setGoals([])
      return
    }
    try {
      setError('')
      const [s, f, g] = await Promise.all([
        api<Scorecard>(`/api/performance/scorecard/${id}`),
        api<FeedbackSummary>(`/api/feedback/summary/${id}`),
        api<Goal[]>(`/api/goals?employeeId=${id}`),
      ])
      setCard(s)
      setSummary(f)
      setGoals(g)
    } catch (err) {
      setError(errorText(err))
    }
  }, [])

  useEffect(() => {
    void load(selected)
  }, [selected, load])

  async function addGoal(event: FormEvent) {
    event.preventDefault()
    try {
      setError('')
      await api('/api/goals', {
        method: 'POST',
        body: JSON.stringify({
          employeeId: Number(selected),
          title,
          description: description || null,
          targetDate: target || null,
          progress: 0,
        }),
      })
      setTitle('')
      setDescription('')
      setTarget('')
      await load(selected)
    } catch (err) {
      setError(errorText(err))
    }
  }

  async function removeGoal(id: number) {
    if (!window.confirm('Delete this goal?')) return
    try {
      await api(`/api/goals/${id}`, { method: 'DELETE' })
      await load(selected)
    } catch (err) {
      setError(errorText(err))
    }
  }

  return (
    <div className="nx-page" style={{ paddingTop: 0 }}>
      <div className="nx-section">
        <h3>Scorecard, goals and 360 feedback</h3>
        <p className="nx-sub">Pick an employee to see their scorecard and manage their goals.</p>
        {error && <p className="nx-error" role="alert">{error}</p>}

        <select className="nx-select" aria-label="Employee" value={selected} onChange={(e) => setSelected(e.target.value)}>
          <option value="">Choose an employee…</option>
          {employees.map((e) => <option key={e.id} value={e.id}>{e.firstName} {e.lastName}</option>)}
        </select>

        {card && (
          <div style={{ marginTop: 14 }}>
            <ScorecardView card={card} feedback={summary} />

            <h4 style={{ marginTop: 22 }}>Goals</h4>
            <form className="nx-form" onSubmit={addGoal}>
              <label>Title<input className="nx-input" required maxLength={150} value={title} onChange={(e) => setTitle(e.target.value)} /></label>
              <label>Description<input className="nx-input" maxLength={500} value={description} onChange={(e) => setDescription(e.target.value)} /></label>
              <label>Target date<input className="nx-input" type="date" value={target} onChange={(e) => setTarget(e.target.value)} /></label>
              <div><button className="nx-btn" type="submit">Add goal</button></div>
            </form>
            <div className="nx-table-wrap">
              <table className="nx-table">
                <thead><tr><th>Goal</th><th>Target</th><th>Status</th><th>Progress</th><th /></tr></thead>
                <tbody>
                  {goals.length === 0 && <tr><td colSpan={5} className="nx-muted">No goals yet.</td></tr>}
                  {goals.map((g) => (
                    <tr key={g.id}>
                      <td><strong>{g.title}</strong><div className="nx-muted">{g.description}</div></td>
                      <td>{g.targetDate ?? '–'}</td>
                      <td><span className={`nx-badge ${g.status}`}>{g.status.replace('_', ' ')}</span></td>
                      <td style={{ minWidth: 130 }}><div className="nx-bar"><span style={{ width: `${g.progress}%` }} /></div> {g.progress}%</td>
                      <td><button type="button" className="nx-btn danger small" onClick={() => removeGoal(g.id)}>Delete</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {summary && summary.comments.length > 0 && (
              <>
                <h4 style={{ marginTop: 22 }}>Anonymous 360 comments</h4>
                <ul>
                  {summary.comments.map((c, i) => (
                    <li key={i}><b>{c.relationship.replace('_', ' ').toLowerCase()}</b> ({c.rating}/5): {c.comments}</li>
                  ))}
                </ul>
              </>
            )}
          </div>
        )}
      </div>
    </div>
  )
}
