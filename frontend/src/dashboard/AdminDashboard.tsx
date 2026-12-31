import { useEffect, useState } from 'react'
import { api, errorText, money } from '../api'
import '../nx.css'

type Stats = {
  headcount: number
  byDepartment: Record<string, number>
  byStatus: Record<string, number>
  joiners: { month: string; count: number }[]
  attendanceTrend: { date: string; present: number; absent: number; onLeave: number }[]
  leaveByStatus: Record<string, number>
  averageRating: number | null
  ratingDistribution: Record<string, number>
  payrollCost: { period: string; totalNet: number; payslips: number }[]
}

type Audit = {
  id: number
  occurredAt: string
  actor: string
  method: string
  path: string
  status: number
  ipAddress: string
}

const COLORS = { present: '#aa48aa', absent: '#e0725f', leave: '#e3b341' }

function HBars({ data }: { data: Record<string, number> }) {
  const entries = Object.entries(data)
  const max = Math.max(1, ...entries.map(([, v]) => v))
  if (entries.length === 0) return <p className="nx-muted">No data yet.</p>
  return (
    <div>
      {entries.map(([label, value]) => (
        <div className="nx-hbar" key={label}>
          <span>{label}</span>
          <div className="nx-bar"><span style={{ width: `${(value / max) * 100}%` }} /></div>
          <strong>{value}</strong>
        </div>
      ))}
    </div>
  )
}

function AttendanceChart({ rows }: { rows: Stats['attendanceTrend'] }) {
  const w = 420
  const h = 160
  const pad = 26
  const max = Math.max(1, ...rows.map((r) => r.present + r.absent + r.onLeave))
  const band = (w - pad * 2) / Math.max(1, rows.length)
  return (
    <svg viewBox={`0 0 ${w} ${h}`} width="100%" role="img" aria-label="Attendance for the last 14 days">
      <line x1={pad} x2={w - pad} y1={h - pad} y2={h - pad} stroke="#efebef" />
      {rows.map((r, i) => {
        const x = pad + i * band + 3
        const bw = Math.max(4, band - 6)
        const hp = ((h - pad * 2) * r.present) / max
        const ha = ((h - pad * 2) * r.absent) / max
        const hl = ((h - pad * 2) * r.onLeave) / max
        const base = h - pad
        return (
          <g key={r.date}>
            <rect x={x} y={base - hp} width={bw} height={hp} fill={COLORS.present} />
            <rect x={x} y={base - hp - ha} width={bw} height={ha} fill={COLORS.absent} />
            <rect x={x} y={base - hp - ha - hl} width={bw} height={hl} fill={COLORS.leave} />
            {i % 2 === 0 && (
              <text x={x + bw / 2} y={h - 8} fontSize="9" textAnchor="middle" fill="#6b7280">{r.date.slice(8)}</text>
            )}
          </g>
        )
      })}
    </svg>
  )
}

function CostChart({ rows }: { rows: Stats['payrollCost'] }) {
  if (rows.length === 0) return <p className="nx-muted">Run payroll to see costs.</p>
  const max = Math.max(1, ...rows.map((r) => Number(r.totalNet)))
  return (
    <div>
      {rows.map((r) => (
        <div className="nx-hbar" key={r.period} style={{ gridTemplateColumns: '110px 1fr 90px' }}>
          <span>{r.period}</span>
          <div className="nx-bar"><span style={{ width: `${(Number(r.totalNet) / max) * 100}%` }} /></div>
          <strong>{money.format(Number(r.totalNet))}</strong>
        </div>
      ))}
    </div>
  )
}

export default function AdminDashboard() {
  const [stats, setStats] = useState<Stats | null>(null)
  const [audit, setAudit] = useState<Audit[]>([])
  const [error, setError] = useState('')

  useEffect(() => {
    api<Stats>('/api/insights/workforce')
      .then(setStats)
      .catch((err) => setError(errorText(err, 'Could not load dashboard statistics.')))
    api<Audit[]>('/api/audit?limit=25')
      .then(setAudit)
      .catch(() => setAudit([]))
  }, [])

  if (!stats) {
    return (
      <section className="nx-page">
        {error ? <p className="nx-error" role="alert">{error}</p> : <p>Loading dashboard…</p>}
      </section>
    )
  }

  return (
    <section className="nx-page">
      <h2>Admin dashboard</h2>
      <p className="nx-sub">Live view of your workforce.</p>
      {error && <p className="nx-error" role="alert">{error}</p>}

      <div className="nx-grid">
        <div className="nx-card"><div className="nx-label">Active headcount</div><div className="nx-stat">{stats.headcount}</div></div>
        <div className="nx-card">
          <div className="nx-label">Leave requests</div>
          <div className="nx-stat">{stats.leaveByStatus.PENDING ?? 0} <small>pending</small></div>
          <p className="nx-muted">{stats.leaveByStatus.APPROVED ?? 0} approved · {stats.leaveByStatus.REJECTED ?? 0} rejected</p>
        </div>
        <div className="nx-card"><div className="nx-label">Average rating</div><div className="nx-stat">{stats.averageRating ?? '–'} <small>of 5</small></div></div>
        <div className="nx-card">
          <div className="nx-label">Status</div>
          <p className="nx-muted" style={{ margin: 0 }}>
            {stats.byStatus.ACTIVE ?? 0} active · {stats.byStatus.ON_NOTICE ?? 0} on notice · {stats.byStatus.OFFBOARDED ?? 0} offboarded
          </p>
        </div>
      </div>

      <div className="nx-section nx-chart-grid">
        <div className="nx-card">
          <div className="nx-chart-title">Attendance, last 14 days</div>
          <AttendanceChart rows={stats.attendanceTrend} />
          <div className="nx-legend">
            <span><i style={{ background: COLORS.present }} />Present</span>
            <span><i style={{ background: COLORS.absent }} />Absent</span>
            <span><i style={{ background: COLORS.leave }} />On leave</span>
          </div>
        </div>
        <div className="nx-card"><div className="nx-chart-title">Headcount by department</div><HBars data={stats.byDepartment} /></div>
        <div className="nx-card"><div className="nx-chart-title">Rating distribution</div><HBars data={stats.ratingDistribution} /></div>
        <div className="nx-card">
          <div className="nx-chart-title">New joiners, last 6 months</div>
          <HBars data={Object.fromEntries(stats.joiners.map((j) => [j.month, j.count]))} />
        </div>
        <div className="nx-card"><div className="nx-chart-title">Net payroll by period</div><CostChart rows={stats.payrollCost} /></div>
      </div>

      <div className="nx-section">
        <h3>Recent activity (audit log)</h3>
        <p className="nx-sub">Changes and payroll access, with who did them. Request contents are not stored.</p>
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead><tr><th>Time</th><th>User</th><th>Action</th><th>Result</th><th>IP</th></tr></thead>
            <tbody>
              {audit.length === 0 && <tr><td colSpan={5} className="nx-muted">No activity recorded yet.</td></tr>}
              {audit.map((a) => (
                <tr key={a.id}>
                  <td>{new Date(a.occurredAt).toLocaleString('en-IN')}</td>
                  <td>{a.actor}</td>
                  <td><code>{a.method} {a.path}</code></td>
                  <td><span className={`nx-badge ${a.status < 400 ? 'good' : 'bad'}`}>{a.status}</span></td>
                  <td>{a.ipAddress}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  )
}
