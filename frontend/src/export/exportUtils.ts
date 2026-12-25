export type Cell = string | number | null | undefined

function toText(value: Cell) {
  return value === null || value === undefined ? '' : String(value)
}

function csvCell(value: Cell) {
  if (typeof value === 'number') return String(value)

  let text = toText(value)
  // Stop spreadsheet formulas from running when the file is opened in Excel
  if (/^[=+\-@\t\r]/.test(text)) text = `'${text}`
  return `"${text.replace(/"/g, '""')}"`
}

function escapeHtml(value: string) {
  return value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

// Downloads a CSV file that opens directly in Excel.
export function downloadCsv(filename: string, headers: string[], rows: Cell[][]) {
  const lines = [headers, ...rows].map((row) => row.map(csvCell).join(','))
  // The byte-order mark makes Excel read symbols such as the rupee sign correctly
  const blob = new Blob(['\uFEFF' + lines.join('\r\n')], {
    type: 'text/csv;charset=utf-8;',
  })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename.endsWith('.csv') ? filename : `${filename}.csv`
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}

// Opens a clean printable table. Choose "Save as PDF" in the print dialog.
export function printReport(title: string, headers: string[], rows: Cell[][]) {
  const win = window.open('', '_blank', 'width=960,height=720')
  if (!win) return false

  const head = headers.map((h) => `<th>${escapeHtml(h)}</th>`).join('')
  const body = rows
    .map(
      (row) =>
        `<tr>${row.map((cell) => `<td>${escapeHtml(toText(cell))}</td>`).join('')}</tr>`,
    )
    .join('')
  const generated = new Date().toLocaleString('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  })

  win.document.write(`<!doctype html>
<html><head><meta charset="utf-8"><title>${escapeHtml(title)}</title>
<style>
  body { font-family: Arial, sans-serif; color: #2d232c; padding: 28px; }
  h1 { font-size: 22px; margin: 0 0 4px; }
  p { margin: 0 0 18px; color: #6e636d; font-size: 13px; }
  table { width: 100%; border-collapse: collapse; font-size: 12px; }
  th { text-align: left; background: #f3edf2; padding: 8px; border: 1px solid #ddd; }
  td { padding: 7px 8px; border: 1px solid #ddd; vertical-align: top; }
  tr:nth-child(even) td { background: #faf7fa; }
  @media print { body { padding: 0; } }
</style></head><body>
<h1>${escapeHtml(title)}</h1>
<p>NexusHR · Generated ${escapeHtml(generated)} · ${rows.length} rows</p>
<table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table>
</body></html>`)
  win.document.close()
  win.focus()
  win.print()
  return true
}