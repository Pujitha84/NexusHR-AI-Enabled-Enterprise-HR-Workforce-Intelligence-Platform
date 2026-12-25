// Small fetch helper used by the newer screens (portal, dashboard, goals...).
// It sends the session cookie, reads JSON, and turns errors into messages.
export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers: Record<string, string> = {}
  if (init.body) headers['Content-Type'] = 'application/json'

  const response = await fetch(path, {
    credentials: 'same-origin',
    ...init,
    headers: { ...headers, ...(init.headers as Record<string, string> | undefined) },
  })

  if (response.status === 204) return undefined as T

  const data = await response.json().catch(() => ({}))
  if (!response.ok) {
    throw new Error(
      (data && (data.message as string)) ||
        (response.status === 429
          ? 'Too many requests. Please wait a minute.'
          : `Request failed (${response.status})`),
    )
  }
  return data as T
}

export const money = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  maximumFractionDigits: 0,
})

export function errorText(err: unknown, fallback = 'Something went wrong.') {
  return err instanceof Error ? err.message : fallback
}
