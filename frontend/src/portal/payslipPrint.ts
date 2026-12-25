import { money } from '../api'

export type PayslipLine = { label: string; amount: number }

export type Payslip = {
  id: number
  employeeId: number
  employeeName: string
  department: string | null
  jobTitle: string | null
  payPeriod: string
  paymentDate: string | null
  earnings: PayslipLine[]
  deductions: PayslipLine[]
  grossPay: number
  totalDeductions: number
  netPay: number
}

function esc(value: unknown) {
  return String(value ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function rows(lines: PayslipLine[]) {
  if (lines.length === 0) return '<tr><td colspan="2">None</td></tr>'
  return lines
    .map((l) => `<tr><td>${esc(l.label)}</td><td class="r">${esc(money.format(Number(l.amount)))}</td></tr>`)
    .join('')
}

/** Opens a printable payslip (use "Save as PDF" in the print dialog). */
export function printPayslipDocument(p: Payslip) {
  const win = window.open('', '_blank', 'width=820,height=900')
  if (!win) {
    alert('Please allow pop-ups to print the payslip.')
    return
  }
  win.document.write(`<!doctype html><html><head><meta charset="utf-8">
<title>Payslip ${esc(p.payPeriod)} - ${esc(p.employeeName)}</title>
<style>
body{font-family:Arial,sans-serif;color:#182338;margin:32px}
h1{margin:0;font-size:22px}.sub{color:#6b7280;margin:4px 0 18px}
table{width:100%;border-collapse:collapse;margin-bottom:16px}
th,td{padding:8px 10px;border:1px solid #e5e7eb;text-align:left;font-size:14px}
th{background:#f8ebf6}.r{text-align:right}
.net{font-size:18px;font-weight:bold;background:#fdf8fc}
.meta{display:grid;grid-template-columns:1fr 1fr;gap:6px 24px;margin-bottom:18px;font-size:14px}
.note{font-size:12px;color:#6b7280;margin-top:20px}
</style></head><body>
<h1>NexusHR Payslip</h1>
<div class="sub">${esc(p.payPeriod)}</div>
<div class="meta">
<div><b>Employee:</b> ${esc(p.employeeName)}</div>
<div><b>Employee ID:</b> ${esc(p.employeeId)}</div>
<div><b>Department:</b> ${esc(p.department ?? '-')}</div>
<div><b>Job title:</b> ${esc(p.jobTitle ?? '-')}</div>
<div><b>Payment date:</b> ${esc(p.paymentDate ?? '-')}</div>
</div>
<table><thead><tr><th>Earnings</th><th class="r">Amount</th></tr></thead><tbody>${rows(p.earnings)}
<tr><td><b>Gross pay</b></td><td class="r"><b>${esc(money.format(Number(p.grossPay)))}</b></td></tr></tbody></table>
<table><thead><tr><th>Deductions</th><th class="r">Amount</th></tr></thead><tbody>${rows(p.deductions)}
<tr><td><b>Total deductions</b></td><td class="r"><b>${esc(money.format(Number(p.totalDeductions)))}</b></td></tr></tbody></table>
<table><tbody><tr class="net"><td>Net pay</td><td class="r">${esc(money.format(Number(p.netPay)))}</td></tr></tbody></table>
<div class="note">System-generated payslip. Tax and PF figures are illustrative.</div>
<script>window.onload=function(){window.print()}</script>
</body></html>`)
  win.document.close()
}
