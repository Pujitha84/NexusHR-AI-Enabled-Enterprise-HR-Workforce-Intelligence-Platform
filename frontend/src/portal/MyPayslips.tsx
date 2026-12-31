import { useEffect, useState } from 'react'
import { api, errorText, money } from '../api'
import { printPayslipDocument, type Payslip } from './payslipPrint'
import '../nx.css'

export default function MyPayslips() {
  const [slips, setSlips] = useState<Payslip[] | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    api<Payslip[]>('/api/me/payslips')
      .then(setSlips)
      .catch((err) => setError(errorText(err, 'Could not load payslips.')))
  }, [])

  return (
    <section className="nx-page">
      <h2>My payslips</h2>
      <p className="nx-sub">Open a payslip and use Save as PDF in the print window.</p>
      {error && <p className="nx-error" role="alert">{error}</p>}
      {slips === null && !error && <p>Loading…</p>}
      {slips && slips.length === 0 && <p className="nx-muted">No payslips yet.</p>}
      {slips && slips.length > 0 && (
        <div className="nx-table-wrap">
          <table className="nx-table">
            <thead>
              <tr><th>Period</th><th>Gross</th><th>Deductions</th><th>Net pay</th><th /></tr>
            </thead>
            <tbody>
              {slips.map((slip) => (
                <tr key={slip.id}>
                  <td>{slip.payPeriod}</td>
                  <td>{money.format(Number(slip.grossPay))}</td>
                  <td>{money.format(Number(slip.totalDeductions))}</td>
                  <td><strong>{money.format(Number(slip.netPay))}</strong></td>
                  <td>
                    <button type="button" className="nx-btn small" onClick={() => printPayslipDocument(slip)}>
                      View / PDF
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
