import '../nx.css'

export type Scorecard = {
  employeeId: number
  employeeName: string
  averageRating: number | null
  latestRating: number | null
  trend: string
  history: { period: string; rating: number }[]
  goalsTotal: number
  goalsCompleted: number
  goalCompletionPercent: number
  goalAverageProgress: number
  feedbackAverage: number | null
  feedbackCount: number
}

export type FeedbackSummary = {
  employeeId: number
  count: number
  overallAverage: number | null
  averageByRelationship: Record<string, number>
  comments: { relationship: string; rating: number; comments: string }[]
}

export function Stars({ value }: { value: number }) {
  return (
    <span className="nx-star" aria-label={`${value} out of 5`}>
      {'★'.repeat(value) + '☆'.repeat(5 - value)}
    </span>
  )
}

/** Small line chart of review ratings over time. */
function TrendChart({ history }: { history: Scorecard['history'] }) {
  if (history.length < 2) return <p className="nx-muted">Needs at least two reviews to show a trend.</p>
  const w = 320
  const h = 110
  const pad = 22
  const x = (i: number) => pad + (i * (w - pad * 2)) / (history.length - 1)
  const y = (r: number) => h - pad - ((r - 1) / 4) * (h - pad * 2)
  const points = history.map((p, i) => `${x(i)},${y(p.rating)}`).join(' ')
  return (
    <svg viewBox={`0 0 ${w} ${h}`} width="100%" role="img" aria-label="Rating trend">
      {[1, 3, 5].map((r) => (
        <g key={r}>
          <line x1={pad} x2={w - pad} y1={y(r)} y2={y(r)} stroke="#efebef" />
          <text x={4} y={y(r) + 4} fontSize="10" fill="#978998">{r}</text>
        </g>
      ))}
      <polyline points={points} fill="none" stroke="#aa48aa" strokeWidth="2.5" />
      {history.map((p, i) => (
        <g key={p.period + i}>
          <circle cx={x(i)} cy={y(p.rating)} r="4" fill="#aa48aa" />
          <text x={x(i)} y={h - 6} fontSize="10" textAnchor="middle" fill="#6b7280">{p.period}</text>
        </g>
      ))}
    </svg>
  )
}

export function ScorecardView({ card, feedback }: { card: Scorecard; feedback?: FeedbackSummary | null }) {
  return (
    <div className="nx-grid">
      <div className="nx-card">
        <div className="nx-label">Performance</div>
        <div className="nx-stat">
          {card.averageRating ?? '–'} <small>avg of 5</small>
        </div>
        <p className="nx-muted">
          Trend: <span className={`nx-badge ${card.trend}`}>{card.trend.replace('_', ' ')}</span>
        </p>
        <TrendChart history={card.history} />
      </div>
      <div className="nx-card">
        <div className="nx-label">Goals</div>
        <div className="nx-stat">
          {card.goalsCompleted}/{card.goalsTotal} <small>completed</small>
        </div>
        <p className="nx-muted">Average progress {card.goalAverageProgress}%</p>
        <div className="nx-bar"><span style={{ width: `${card.goalAverageProgress}%` }} /></div>
      </div>
      <div className="nx-card">
        <div className="nx-label">360 feedback</div>
        <div className="nx-stat">
          {card.feedbackAverage ?? '–'} <small>avg of 5 ({card.feedbackCount})</small>
        </div>
        {feedback && Object.keys(feedback.averageByRelationship).length > 0 && (
          <ul className="nx-muted" style={{ paddingLeft: 18 }}>
            {Object.entries(feedback.averageByRelationship).map(([rel, avg]) => (
              <li key={rel}>{rel.replace('_', ' ').toLowerCase()}: {avg}</li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
