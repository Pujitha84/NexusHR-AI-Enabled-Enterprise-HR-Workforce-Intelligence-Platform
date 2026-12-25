import { useState } from 'react'
import type { AuthUser } from '../auth'
import LeaveManagement from '../LeaveManagement'
import NotificationBell from '../notifications/NotificationBell'
import MyDashboard from './MyDashboard'
import MyPayslips from './MyPayslips'
import MyPerformance from './MyPerformance'
import MySkills from './MySkills'
import TeamDashboard from './TeamDashboard'
import '../nx.css'

type Tab = 'home' | 'leave' | 'payslips' | 'performance' | 'skills' | 'team'

/** Workspace for employees and managers (HR uses the main admin app). */
export default function Portal({ user }: { user: AuthUser }) {
  const isManager = user.role === 'MANAGER'
  const [tab, setTab] = useState<Tab>(isManager ? 'team' : 'home')
  const employeeId = Number(user.employeeId)

  const tabs: { id: Tab; label: string }[] = [
    ...(isManager ? [{ id: 'team' as Tab, label: 'My team' }] : []),
    { id: 'home', label: 'My day' },
    { id: 'leave', label: 'Leave' },
    { id: 'payslips', label: 'Payslips' },
    { id: 'performance', label: 'Performance' },
    { id: 'skills', label: 'Skills' },
  ]

  return (
    <div>
      <div className="nx-topbar">
        <strong>NexusHR {isManager ? 'Manager' : 'Employee'} workspace</strong>
        <NotificationBell />
      </div>
      <nav className="nx-tabs" aria-label="Sections">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            className={`nx-tab${tab === t.id ? ' active' : ''}`}
            aria-current={tab === t.id ? 'page' : undefined}
            onClick={() => setTab(t.id)}
          >
            {t.label}
          </button>
        ))}
      </nav>

      {tab === 'team' && isManager && <TeamDashboard />}
      {tab === 'home' && <MyDashboard />}
      {tab === 'leave' && <LeaveManagement />}
      {tab === 'payslips' && <MyPayslips />}
      {tab === 'performance' && <MyPerformance employeeId={employeeId} />}
      {tab === 'skills' && <MySkills />}
    </div>
  )
}
