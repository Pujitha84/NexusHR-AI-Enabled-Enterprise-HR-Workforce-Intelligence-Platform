import './ExportButtons.css'
import { useState } from 'react'
import { downloadCsv, printReport, type Cell } from './exportUtils'

type Props = {
  filename: string
  title: string
  headers: string[]
  rows: Cell[][]
}

export default function ExportButtons({ filename, title, headers, rows }: Props) {
  const [message, setMessage] = useState('')

  function handlePrint() {
    const opened = printReport(title, headers, rows)
    setMessage(opened ? '' : 'Allow pop-ups for this site to print or save as PDF.')
  }

  return (
    <div className="export-buttons">
      <button
        type="button"
        onClick={() => downloadCsv(filename, headers, rows)}
        disabled={rows.length === 0}
        title="Downloads a file that opens in Excel"
      >
        Export Excel (CSV)
      </button>
      <button
        type="button"
        onClick={handlePrint}
        disabled={rows.length === 0}
        title="Opens a print view. Choose Save as PDF."
      >
        Print / PDF
      </button>
      {message && (
        <span role="alert" className="export-message">
          {message}
        </span>
      )}
    </div>
  )
}