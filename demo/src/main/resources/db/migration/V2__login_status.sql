-- A login can be switched off, and session_version ends every session and
-- token issued before it last changed.
ALTER TABLE app_users ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE app_users ADD COLUMN session_version INTEGER NOT NULL DEFAULT 0;

-- Switch off logins left behind by people who were offboarded or deleted.
UPDATE app_users u
SET enabled = FALSE
WHERE u.employee_id IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM employees e
      WHERE e.id = u.employee_id
        AND e.status IS DISTINCT FROM 'OFFBOARDED');
