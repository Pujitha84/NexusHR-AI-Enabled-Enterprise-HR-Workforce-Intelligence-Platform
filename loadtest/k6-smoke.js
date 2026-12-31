// Load test with k6 (https://k6.io):
//   k6 run -e BASE_URL=http://localhost:8080 -e EMAIL=hr@nexushr.demo -e PASSWORD=Demo@2026 loadtest/k6-smoke.js
// Uses the JWT endpoints, so no cookies are needed. The login rate limit is
// 10 per minute per IP, so each virtual user logs in once and reuses its token.
import http from 'k6/http'
import { check, sleep } from 'k6'

const BASE = __ENV.BASE_URL || 'http://localhost:8080'

export const options = {
  stages: [
    { duration: '20s', target: 20 },
    { duration: '40s', target: 50 },
    { duration: '20s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],     // under 1% errors
    http_req_duration: ['p(95)<300'],   // 95% of calls under 300 ms (spec target)
  },
}

export function setup() {
  const res = http.post(
    `${BASE}/api/auth/token`,
    JSON.stringify({ email: __ENV.EMAIL, password: __ENV.PASSWORD }),
    { headers: { 'Content-Type': 'application/json' } },
  )
  check(res, { 'logged in': (r) => r.status === 200 })
  return { token: res.json('accessToken') }
}

export default function (data) {
  const headers = { Authorization: `Bearer ${data.token}` }
  const calls = ['/api/employees', '/api/leaves', '/api/insights/workforce', '/api/payroll']
  for (const path of calls) {
    const res = http.get(`${BASE}${path}`, { headers })
    check(res, { [`${path} ok`]: (r) => r.status === 200 })
  }
  sleep(1)
}
