import { useCallback, useEffect, useState } from 'react'
import { api, errorText, money } from '../api'
import { printPayslipDocument, type Payslip } from '../portal/payslipPrint'
import '../nx.css'

type Emp = { id: number; firstName: string; lastName: string; status: string }
type Structure = { employeeId: number; basicSalary: number; allowances: number }
type RunSummary = { payPeriod: string; created: number; skipped: number; totalNet: number; notes: string[] }
type Row = { id: number; employeeId: number; payPeriod: string }

function thisMonth() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}

export default function PayrollAutomation() {
  const [employees, setEmployees] = useState<Emp[]>([])
  const [structures, setStructures] = useState<Structure[]>([])
  const [edits, setEdits] = useState<Record<number, { basic: string; allow: string }>>({})
  const [month, setMonth] = useState(thisMonth())
  const [summary, setSummary] = useState<RunSummary | null>(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)

  const load = useCallback(async () => {
    try {
      const [e, s] = await Promise.all([
        api<Emp[]>('/api/employees'),
        api<Structure[]>('/api/payroll/structures'),
      ])
      setEmployees(e.filter((x) => x.status !== 'OFFBOARDED'))
      setStructures(s)
    } catch (err) {
      setError(errorText(err))
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  function structureOf(id: number) {
    return structures.find((s) => s.employeeId === id)
  }

  async function saveStructure(id: number) {
    const edit = edits[id]
    const current = structureOf(id)
    const basic = edit?.basic ?? String(current?.basicSalary ?? '')
    const allow = edit?.allow ?? String(current?.allowances ?? '0')
    try {
      setError('')
      setNotice('')
      await api(`/api/payroll/structures/${id}`, {
        method: 'PUT',
        body: JSON.stringify({ basicSalary: Number(basic), allowances: Number(allow || 0) }),
      })
      setNotice('Salary saved.')
      setEdits((e) => {
        const copy = { ...e }
        delete copy[id]
        return copy
      })
      await load()
    } catch (err) {
      setError(errorText(err))
    }
  }

  async function runPayroll() {
    setBusy(true)
    setError('')
    setNotice('')
    try {
      const result = await api<RunSummary>(`/api/payroll/run?month=${month}`, { method: 'POST' })
      setSummary(result)
      setNotice('Payroll run finished. Reload the payroll list above to see the new records.')
    } catch (err) {
      setError(errorText(err))
    } finally {
      setBusy(false)
    }
  }

  async function openPayslip(id: number) {
    try {
      printPayslipDocument(await api<Payslip>(`/api/payroll/${id}/payslip`))
    } catch (err) {
      setError(errorText(err))
    }
  }

  const [rows, setRows] = useState<Row[]>([])
  async function loadPeriodRows() {
    try {
      const all = await api<Row[]>('/api/payroll')
      setRows(all.slice(0, 15))
    } catch (err) {
      setError(errorText(err))
    }
  }

  return (
    <div className="nx-page" style={{ paddingTop: 0 }}>
      <div className="nx-section">
        <h3>Automated payroll run</h3>
        <p className="nx-sub">
          Set each salary once, then run a month. Loss of pay comes from absences, and PF, professional tax and
          income tax are calculated (simplified, for illustration).
        </p>
        {error && <p className="nx-error" role="alert">{error}</p>}
        {notice && <p className="nx-notice" role="status">{notice}</p>}

        <div className="nx-row">
          <label>
            Month{' '}
            <input className="nx-input" type="month" value={month} max={thisMonth()} onChange={(e) => setMonth(e.target.value)} />
          </label>
          <button type="button" className="nx-btn" disabled={busy || !month} onClick={runPayroll}>
            {busy ? 'Running…' : 'Run payroll'}
          </button>
        </div>

        {summary && (
          <div className="nx-card" style={{ marginTop: 12 }}>
            <strong>{summary.payPeriod}</strong>: {summary.created} payslips created, {summary.skipped} skipped,
            total net {money.format(Number(summary.totalNet))}.
            {summary.notes.length > 0 && (
              <ul className="nx-muted">{summary.notes.map((n) => <li key={n}>{n}</li>)}</ul>
            )}
          </div>
        )}

        <div className="nx-table-wrap" style={{ marginTop: 14 }}>
          <table className="nx-table">
            <thead><tr><th>Employee</th><th>Monthly basic (₹)</th><th>Allowances (₹)</th><th /></tr></thead>
            <tbody>
              {employees.map((e) => {
                const s = structureOf(e.id)
                const edit = edits[e.id]
                return (
                  <tr key={e.id}>
                    <td>{e.firstName} {e.lastName}</td>
                    <td>
                      <input
                        className="nx-input"
                        type="number"
                        min={0}
                        aria-label={`Basic salary for ${e.firstName}`}
                        value={edit?.basic ?? (s ? String(s.basicSalary) : '')}
                        onChange={(ev) => setEdits({ ...edits, [e.id]: { basic: ev.target.value, allow: edit?.allow ?? String(s?.allowances ?? 0) } })}
                      />
                    </td>
                    <td>
                      <input
                        className="nx-input"
                        type="number"
                        min={0}
                        aria-label={`Allowances for ${e.firstName}`}
                        value={edit?.allow ?? (s ? String(s.allowances) : '0')}
                        onChange={(ev) => setEdits({ ...edits, [e.id]: { basic: edit?.basic ?? String(s?.basicSalary ?? ''), allow: ev.target.value } })}
                      />
                    </td>
                    <td><button type="button" className="nx-btn ghost small" onClick={() => saveStructure(e.id)}>Save</button></td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>

        <h4 style={{ marginTop: 22 }}>Detailed payslips</h4>
        <button type="button" className="nx-btn ghost small" onClick={loadPeriodRows}>Show recent payslips</button>
        {rows.length > 0 && (
          <ul>
            {rows.map((r) => (
              <li key={r.id}>
                Employee #{r.employeeId} · {r.payPeriod}{' '}
                <button type="button" className="nx-btn small" onClick={() => openPayslip(r.id)}>Open payslip</button>
              </li>
            ))}
          </ul>
        )}
      </div>
    </div>
  )
}
