import './NotificationBell.css'
import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { getCurrentUser } from '../auth'

type Item = {
  id: number
  title: string
  message: string
  type: string
  read: boolean
  createdAt: string
}

const POLL_MS = 30000

function formatTime(value: string) {
  return new Date(value).toLocaleString('en-IN', {
    dateStyle: 'medium',
    timeStyle: 'short',
  })
}

async function readError(response: Response, fallback: string) {
  const data = await response.json().catch(() => ({}))
  return data.message || fallback
}

export default function NotificationBell() {
  const [open, setOpen] = useState(false)
  const [items, setItems] = useState<Item[]>([])
  const [isHr, setIsHr] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [showForm, setShowForm] = useState(false)
  const [title, setTitle] = useState('')
  const [message, setMessage] = useState('')
  const [sending, setSending] = useState(false)
  const wrapRef = useRef<HTMLDivElement | null>(null)

  const unread = items.filter((item) => !item.read).length

  const refresh = useCallback(async () => {
    try {
      const response = await fetch('/api/notifications/me', {
        credentials: 'same-origin',
      })
      if (!response.ok) {
        throw new Error(
          await readError(response, `Could not load notifications (${response.status}).`),
        )
      }
      setItems(await response.json())
      setError('')
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load notifications.')
    }
  }, [])

  useEffect(() => {
    void refresh()
    const timer = window.setInterval(() => void refresh(), POLL_MS)
    return () => window.clearInterval(timer)
  }, [refresh])

  // Real-time push (Server-Sent Events). Polling above stays as a fallback.
  useEffect(() => {
    if (typeof EventSource === 'undefined') return
    const source = new EventSource('/api/notifications/me/stream')
    source.addEventListener('notification', () => void refresh())
    return () => source.close()
  }, [refresh])

  useEffect(() => {
    getCurrentUser()
      .then((user) => setIsHr(user?.role === 'HR'))
      .catch(() => setIsHr(false))
  }, [])

  // Close the panel when clicking outside it or pressing Escape
  useEffect(() => {
    if (!open) return
    function onClick(event: MouseEvent) {
      if (wrapRef.current && !wrapRef.current.contains(event.target as Node)) {
        setOpen(false)
      }
    }
    function onKey(event: KeyboardEvent) {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('mousedown', onClick)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onClick)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  function toggle() {
    const next = !open
    setOpen(next)
    if (next) void refresh()
  }

  async function markRead(item: Item) {
    if (item.read) return
    setItems((current) =>
      current.map((entry) => (entry.id === item.id ? { ...entry, read: true } : entry)),
    )
    try {
      const response = await fetch(`/api/notifications/me/${item.id}/read`, {
        method: 'PATCH',
        credentials: 'same-origin',
      })
      if (!response.ok) throw new Error('Could not mark as read.')
    } catch {
      void refresh()
    }
  }

  async function markAllRead() {
    setItems((current) => current.map((entry) => ({ ...entry, read: true })))
    try {
      const response = await fetch('/api/notifications/me/read-all', {
        method: 'PATCH',
        credentials: 'same-origin',
      })
      if (!response.ok) throw new Error('Could not mark all as read.')
    } catch {
      void refresh()
    }
  }

  async function sendAnnouncement(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setError('')
    setNotice('')
    if (!title.trim() || !message.trim()) {
      setError('Add a title and a message.')
      return
    }
    setSending(true)
    try {
      const response = await fetch('/api/notifications/announcements', {
        method: 'POST',
        credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ title, message }),
      })
      if (!response.ok) {
        throw new Error(await readError(response, 'Could not send the announcement.'))
      }
      const data: { sent: number } = await response.json()
      setTitle('')
      setMessage('')
      setShowForm(false)
      setNotice(`Announcement sent to ${data.sent} employees.`)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not send the announcement.')
    } finally {
      setSending(false)
    }
  }

  return (
    <div className="notif-wrap" ref={wrapRef}>
      <button
        type="button"
        className="icon-button notif-bell"
        aria-label={unread > 0 ? `Notifications, ${unread} unread` : 'Notifications'}
        aria-haspopup="true"
        aria-expanded={open}
        onClick={toggle}
      >
        <svg
          className="notif-icon"
          width="20"
          height="20"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
          <path d="M13.73 21a2 2 0 0 1-3.46 0" />
        </svg>
        {unread > 0 && (
          <span className="notif-badge">{unread > 9 ? '9+' : unread}</span>
        )}
      </button>

      {open && (
        <div className="notif-panel" role="dialog" aria-label="Notifications">
          <div className="notif-head">
            <strong>Notifications</strong>
            <span className="notif-head-actions">
              {isHr && (
                <button type="button" onClick={() => setShowForm((current) => !current)}>
                  {showForm ? 'Close' : 'Announce'}
                </button>
              )}
              <button type="button" onClick={() => void markAllRead()} disabled={unread === 0}>
                Mark all read
              </button>
            </span>
          </div>

          {error && <p role="alert" className="notif-error">{error}</p>}
          {notice && <p role="status" className="notif-notice">{notice}</p>}

          {isHr && showForm && (
            <form className="notif-form" onSubmit={sendAnnouncement}>
              <label htmlFor="notif-title">Title</label>
              <input
                id="notif-title"
                maxLength={150}
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
              <label htmlFor="notif-message">Message to all employees</label>
              <textarea
                id="notif-message"
                maxLength={1000}
                value={message}
                onChange={(e) => setMessage(e.target.value)}
              />
              <button type="submit" disabled={sending}>
                {sending ? 'Sending...' : 'Send announcement'}
              </button>
            </form>
          )}

          {items.length === 0 ? (
            <p className="notif-empty">You are all caught up.</p>
          ) : (
            <ul className="notif-list">
              {items.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    className={`notif-item ${item.read ? '' : 'unread'}`}
                    onClick={() => void markRead(item)}
                  >
                    <span className="notif-title-row">
                      <span className={`notif-dot notif-dot-${item.type.toLowerCase()}`} />
                      <strong>{item.title}</strong>
                    </span>
                    <span className="notif-message">{item.message}</span>
                    <span className="notif-time">{formatTime(item.createdAt)}</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  )
}