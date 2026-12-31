import { useEffect, useState } from 'react'
import { api, errorText } from '../api'
import '../nx.css'

type Skill = { skillName: string; level: number }

export default function MySkills() {
  const [skills, setSkills] = useState<Skill[]>([])
  const [name, setName] = useState('')
  const [level, setLevel] = useState(3)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')

  useEffect(() => {
    api<Skill[]>('/api/me/skills')
      .then(setSkills)
      .catch((err) => setError(errorText(err, 'Could not load skills.')))
  }, [])

  function add() {
    const trimmed = name.trim()
    if (!trimmed) return
    const rest = skills.filter((s) => s.skillName.toLowerCase() !== trimmed.toLowerCase())
    setSkills([...rest, { skillName: trimmed, level }])
    setName('')
    setNotice('')
  }

  async function save() {
    try {
      setError('')
      const saved = await api<Skill[]>('/api/me/skills', {
        method: 'PUT',
        body: JSON.stringify(skills.map((s) => ({ skillName: s.skillName, level: s.level }))),
      })
      setSkills(saved)
      setNotice('Skills saved.')
    } catch (err) {
      setError(errorText(err))
    }
  }

  return (
    <section className="nx-page">
      <h2>My skills</h2>
      <p className="nx-sub">
        Rate yourself from 1 (beginner) to 5 (expert). HR compares this with what your department needs.
      </p>
      {error && <p className="nx-error" role="alert">{error}</p>}
      {notice && <p className="nx-notice" role="status">{notice}</p>}

      <div className="nx-row">
        <input
          className="nx-input"
          placeholder="Skill, e.g. Java"
          value={name}
          maxLength={60}
          aria-label="Skill name"
          onChange={(e) => setName(e.target.value)}
        />
        <select className="nx-select" value={level} aria-label="Skill level" onChange={(e) => setLevel(Number(e.target.value))}>
          {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>Level {n}</option>)}
        </select>
        <button type="button" className="nx-btn ghost" onClick={add}>Add skill</button>
        <button type="button" className="nx-btn" onClick={save}>Save changes</button>
      </div>

      <div className="nx-table-wrap" style={{ marginTop: 14 }}>
        <table className="nx-table">
          <thead><tr><th>Skill</th><th>Level</th><th /></tr></thead>
          <tbody>
            {skills.length === 0 && <tr><td colSpan={3} className="nx-muted">No skills added yet.</td></tr>}
            {skills.map((s) => (
              <tr key={s.skillName}>
                <td>{s.skillName}</td>
                <td>
                  <select
                    className="nx-select"
                    value={s.level}
                    aria-label={`Level for ${s.skillName}`}
                    onChange={(e) =>
                      setSkills(skills.map((x) => x.skillName === s.skillName ? { ...x, level: Number(e.target.value) } : x))
                    }
                  >
                    {[1, 2, 3, 4, 5].map((n) => <option key={n} value={n}>{n}</option>)}
                  </select>
                </td>
                <td>
                  <button type="button" className="nx-btn danger small" onClick={() => setSkills(skills.filter((x) => x.skillName !== s.skillName))}>
                    Remove
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
