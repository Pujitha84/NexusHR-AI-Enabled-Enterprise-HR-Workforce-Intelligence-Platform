import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { api, errorText } from '../api'
import '../nx.css'

type Role = 'EMPLOYEE' | 'MANAGER'

type LoginInfo = {
  id: number
  email: string
  role: string
  enabled: boolean
  mustChangePassword: boolean
}

type EmployeeLogin = {
  employeeId: number
  name: string
  email: string
  department: string
  status: string
  login: LoginInfo | null
}

type NewPassword = { login: LoginInfo; temporaryPassword: string }

type Handover = { name: string; email: string; password: string }

function loginState(login: LoginInfo | null) {
  if (!login) return { label: 'No login', tone: '' }
  if (!login.enabled) return { label: 'Off', tone: 'bad' }
  if (login.mustChangePassword) return { label: 'Temporary password', tone: 'warn' }
  return { label: 'Active', tone: 'good' }
}

/** HR creates, resets and switches off employee and manager logins. */
export default function EmployeeLogins() {
  const [rows, setRows] = useState<EmployeeLogin[]>([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [handover, setHandover] = useState<Handover | null>(null)
  const [employeeId, setEmployeeId] = useState('')
  const [email, setEmail] = useState('')
  const [role, setRole] = useState<Role>('EMPLOYEE')

  const load = useCallback(async () => {
    try {
      setRows(await api<EmployeeLogin[]>('/api/accounts'))
    } catch (err) {
      setError(errorText(err, 'Could not load logins.'))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void load()
  }, [load])

  async function run(action: () => Promise<void>) {
    setBusy(true)
    setError('')
    setNotice('')
    setHandover(null)
    try {
      await action()
      await load()
    } catch (err) {
      setError(errorText(err))
    } finally {
      setBusy(false)
    }
  }

  function chooseEmployee(id: string) {
    setEmployeeId(id)
    setEmail(rows.find((row) => String(row.employeeId) === id)?.email ?? '')
  }

  function createLogin(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const name = rows.find((row) => String(row.employeeId) === employeeId)?.name ?? ''
    void run(async () => {
      const created = await api<NewPassword>('/api/accounts', {
        method: 'POST',
        body: JSON.stringify({ employeeId: Number(employeeId), email, role }),
      })
      setHandover({ name, email: created.login.email, password: created.temporaryPassword })
      setEmployeeId('')
      setEmail('')
      setRole('EMPLOYEE')
    })
  }

  function resetPassword(row: EmployeeLogin, login: LoginInfo) {
    if (!window.confirm(`Reset the password for ${row.name}? They will be signed out.`)) return
    void run(async () => {
      const reset = await api<NewPassword>(`/api/accounts/${login.id}/reset-password`, {
        method: 'POST',
      })
      setHandover({ name: row.name, email: reset.login.email, password: reset.temporaryPassword })
    })
  }

  function update(row: EmployeeLogin, login: LoginInfo, change: { role?: Role; enabled?: boolean }) {
    if (
      change.enabled === false &&
      !window.confirm(`Switch off the login for ${row.name}? They will be signed out.`)
    )
      return
    void run(async () => {
      await api(`/api/accounts/${login.id}`, { method: 'PUT', body: JSON.stringify(change) })
      setNotice(`The login for ${row.name} was updated.`)
    })
  }

  const withoutLogin = rows.filter((row) => !row.login)

  return (
    <section className="nx-page">
      <h2>Employee logins</h2>
      <p className="nx-sub">
        Give people access to their own workspace. Each new login gets a temporary
        password that they replace the first time they sign in.
      </p>

      {error && <p className="nx-error" role="alert">{error}</p>}
      {notice && <p className="nx-notice" role="status">{notice}</p>}

      {handover && (
        <div className="nx-notice" role="status">
          <strong>Temporary password for {handover.name}</strong>
          <p style={{ margin: '6px 0' }}>
            Email: <code>{handover.email}</code>
            <br />
            Password: <code>{handover.password}</code>
          </p>
          <p style={{ margin: '6px 0' }}>
            Pass it on privately. It is shown only once.
          </p>
          <button type="button" className="nx-btn ghost small" onClick={() => setHandover(null)}>
            Done
          </button>
        </div>
      )}

      <div className="nx-card">
        <h4>Create a login</h4>
        {!loading && withoutLogin.length === 0 ? (
          <p className="nx-muted">Everyone has a login.</p>
        ) : (
          <form className="nx-form" onSubmit={createLogin}>
            <label>
              Employee
              <select
                className="nx-select"
                required
                value={employeeId}
                onChange={(event) => chooseEmployee(event.target.value)}
              >
                <option value="">Choose an employee</option>
                {withoutLogin.map((row) => (
                  <option key={row.employeeId} value={row.employeeId}>
                    {row.name} ({row.department})
                  </option>
                ))}
              </select>
            </label>
            <label>
              Login email
              <input
                className="nx-input"
                type="email"
                required
                value={email}
                onChange={(event) => setEmail(event.target.value)}
              />
            </label>
            <label>
              Role
              <select
                className="nx-select"
                value={role}
                onChange={(event) => setRole(event.target.value as Role)}
              >
                <option value="EMPLOYEE">Employee</option>
                <option value="MANAGER">Manager</option>
              </select>
            </label>
            <button type="submit" className="nx-btn" disabled={busy}>
              Create login
            </button>
          </form>
        )}
      </div>

      <div className="nx-section nx-table-wrap">
        <table className="nx-table">
          <thead>
            <tr>
              <th>Employee</th>
              <th>Login email</th>
              <th>Role</th>
              <th>Login</th>
              <th>Actions</th>
            </tr>
          </thead>
          <tbody>
            {loading ? (
              <tr><td colSpan={5}>Loading logins…</td></tr>
            ) : rows.length === 0 ? (
              <tr><td colSpan={5}>Add an employee first, then create their login here.</td></tr>
            ) : (
              rows.map((row) => {
                const { login } = row
                const state = loginState(login)
                const managed = login !== null && login.role !== 'HR'
                return (
                  <tr key={row.employeeId}>
                    <td>
                      {row.name}
                      <div className="nx-muted">
                        {row.department}
                        {row.status === 'OFFBOARDED' && ' · Offboarded'}
                      </div>
                    </td>
                    <td>{login?.email ?? '—'}</td>
                    <td>
                      {managed ? (
                        <select
                          className="nx-select"
                          aria-label={`Role for ${row.name}`}
                          value={login.role}
                          disabled={busy}
                          onChange={(event) =>
                            update(row, login, { role: event.target.value as Role })
                          }
                        >
                          <option value="EMPLOYEE">Employee</option>
                          <option value="MANAGER">Manager</option>
                        </select>
                      ) : (
                        (login?.role ?? '—')
                      )}
                    </td>
                    <td><span className={`nx-badge ${state.tone}`}>{state.label}</span></td>
                    <td>
                      {managed && (
                        <div className="nx-row">
                          <button
                            type="button"
                            className="nx-btn ghost small"
                            disabled={busy}
                            onClick={() => resetPassword(row, login)}
                          >
                            Reset password
                          </button>
                          <button
                            type="button"
                            className={`nx-btn small ${login.enabled ? 'danger' : 'ghost'}`}
                            disabled={busy}
                            onClick={() => update(row, login, { enabled: !login.enabled })}
                          >
                            {login.enabled ? 'Switch off' : 'Switch on'}
                          </button>
                        </div>
                      )}
                    </td>
                  </tr>
                )
              })
            )}
          </tbody>
        </table>
      </div>
    </section>
  )
}
