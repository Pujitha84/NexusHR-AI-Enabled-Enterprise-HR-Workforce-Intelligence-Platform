import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, errorText } from '../api'
import '../nx.css'

type Score = {
  employeeId: number
  employeeName: string
  department: string
  score: number | null
  level: string
  drivers: string[]
}
type Engagement = {
  averageScore: number | null
  distribution: Record<string, number>
  items: Score[]
}
type DeptGap = {
  department: string
  headcount: number
  employeesWithGaps: number
  averageGap: number
  topGaps: { skill: string; employeesAffected: number; averageGap: number }[]
}
type EmpGap = {
  employeeId: number
  employeeName: string
  department: string
  jobTitle: string
  totalGap: number
  gaps: { skill: string; required: number; actual: number; gap: number }[]
  suggestedTraining: string[]
}
type SkillReport = { departments: DeptGap[]; employees: EmpGap[] }
type Requirement = { id: number; department: string; skillName: string; requiredLevel: number }

export default function SkillEngagement() {
  const [engagement, setEngagement] = useState<Engagement | null>(null)
  const [report, setReport] = useState<SkillReport | null>(null)
  const [requirements, setRequirements] = useState<Requirement[]>([])
  const [error, setError] = useState('')

  const [dept, setDept] = useState('')
  const [skill, setSkill] = useState('')
  const [level, setLevel] = useState(3)

  const load = useCallback(async () => {
    try {
      setError('')
      const [e, r, q] = await Promise.all([
        api<Engagement>('/api/insights/engagement'),
        api<SkillReport>('/api/insights/skill-gaps'),
        api<Requirement[]>('/api/skills/requirements'),
      ])
      setEngagement(e)
      setReport(r)
      setRequirements(q)
    } catch (err) {
      setError(errorText(err, 'Could not load skill and engagement insights.'))
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function addRequirement(event: FormEvent) {
    event.preventDefault()
    try {
      setError('')
      await api('/api/skills/requirements', {
        method: 'POST',
        body: JSON.stringify({ department: dept, skillName: skill, requiredLevel: level }),
      })
      setSkill('')
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  async function removeRequirement(id: number) {
    try {
      await api(`/api/skills/requirements/${id}`, { method: 'DELETE' })
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  return (
    <div className="nx-page" style={{ paddingTop: 0 }}>
      {error && <p className="nx-error" role="alert">{error}</p>}

      <div className="nx-section">
        <h3>Engagement scores</h3>
        <p className="nx-sub">
          Built from attendance (30%), performance ratings (30%), goal progress (20%) and 360 feedback (20%).
        </p>
        {engagement && (
          <>
            <div className="nx-grid">
              <div className="nx-card"><div className="nx-label">Company average</div><div className="nx-stat">{engagement.averageScore ?? '–'} <small>/ 100</small></div></div>
              {Object.entries(engagement.distribution).map(([lvl, n]) => (
                <div className="nx-card" key={lvl}>
                  <div className="nx-label">{lvl}</div>
                  <div className="nx-stat">{n}</div>
                </div>
              ))}
            </div>
            <div className="nx-table-wrap" style={{ marginTop: 14 }}>
              <table className="nx-table">
                <thead><tr><th>Employee</th><th>Department</th><th>Score</th><th>Why</th></tr></thead>
                <tbody>
                  {engagement.items.map((s) => (
                    <tr key={s.employeeId}>
                      <td>{s.employeeName}</td>
                      <td>{s.department}</td>
                      <td>{s.score ?? '–'} <span className={`nx-badge ${s.level}`}>{s.level}</span></td>
                      <td><ul style={{ margin: 0, paddingLeft: 16 }}>{s.drivers.map((d) => <li key={d}>{d}</li>)}</ul></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>

      <div className="nx-section">
        <h3>Skill gap analysis</h3>
        <p className="nx-sub">Compares each person&apos;s skill levels with what their department requires.</p>
        {report && report.departments.length === 0 && (
          <p className="nx-muted">Add department skill requirements below to see gaps.</p>
        )}
        {report && report.departments.length > 0 && (
          <div className="nx-grid">
            {report.departments.map((d) => (
              <div className="nx-card" key={d.department}>
                <h4>{d.department}</h4>
                <p className="nx-muted">
                  {d.employeesWithGaps} of {d.headcount} people have gaps · average gap {d.averageGap}
                </p>
                <ul style={{ paddingLeft: 18, margin: 0 }}>
                  {d.topGaps.map((g) => (
                    <li key={g.skill}>{g.skill}: {g.employeesAffected} people, avg gap {g.averageGap}</li>
                  ))}
                  {d.topGaps.length === 0 && <li>No gaps 🎉</li>}
                </ul>
              </div>
            ))}
          </div>
        )}
        {report && report.employees.length > 0 && (
          <div className="nx-table-wrap" style={{ marginTop: 14 }}>
            <table className="nx-table">
              <thead><tr><th>Employee</th><th>Gaps</th><th>Suggested training</th></tr></thead>
              <tbody>
                {report.employees.map((e) => (
                  <tr key={e.employeeId}>
                    <td><strong>{e.employeeName}</strong><div className="nx-muted">{e.jobTitle} · {e.department}</div></td>
                    <td>
                      {e.gaps.map((g) => (
                        <div key={g.skill}>{g.skill}: {g.actual}/{g.required}</div>
                      ))}
                    </td>
                    <td><ul style={{ margin: 0, paddingLeft: 16 }}>{e.suggestedTraining.map((t) => <li key={t}>{t}</li>)}</ul></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="nx-section">
        <h3>Department skill requirements</h3>
        <form className="nx-form" onSubmit={addRequirement}>
          <label>Department<input className="nx-input" required maxLength={100} value={dept} onChange={(e) => setDept(e.target.value)} /></label>
          <label>Skill<input className="nx-input" required maxLength={60} value={skill} onChange={(e) => setSkill(e.target.value)} /></label>
          <label>
            Required level
            <select className="nx-select" value={level} onChange={(e) => setLevel(Number(e.target.value))}>
              {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n}</option>)}
            </select>
          </label>
          <div><button className="nx-btn" type="submit">Add requirement</button></div>
        </form>
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead><tr><th>Department</th><th>Skill</th><th>Level</th><th /></tr></thead>
            <tbody>
              {requirements.map((r) => (
                <tr key={r.id}>
                  <td>{r.department}</td><td>{r.skillName}</td><td>{r.requiredLevel}</td>
                  <td><button type="button" className="nx-btn danger small" onClick={() => removeRequirement(r.id)}>Remove</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  )
}
