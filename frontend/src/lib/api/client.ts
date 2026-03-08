const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'

export class ApiError extends Error {
  status: number
  correlationId?: string

  constructor(message: string, status: number, correlationId?: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.correlationId = correlationId
  }
}

function buildUrl(path: string, query?: Record<string, string | undefined>) {
  const url = new URL(`${API_BASE_URL}${path}`, window.location.origin)

  if (query) {
    for (const [key, value] of Object.entries(query)) {
      if (value) {
        url.searchParams.set(key, value)
      }
    }
  }

  return `${url.pathname}${url.search}`
}

interface ApiRequestOptions<TBody> {
  method?: 'GET' | 'POST'
  body?: TBody
  query?: Record<string, string | undefined>
  headers?: Record<string, string>
}

export async function apiRequest<TResponse, TBody = undefined>(
  path: string,
  options?: ApiRequestOptions<TBody>,
): Promise<TResponse> {
  const response = await fetch(buildUrl(path, options?.query), {
    method: options?.method ?? 'GET',
    headers: {
      'Content-Type': 'application/json',
      ...(options?.headers ?? {}),
    },
    body: options?.body ? JSON.stringify(options.body) : undefined,
  })

  if (!response.ok) {
    const maybeError = (await response.json().catch(() => null)) as
      | { message?: string; correlationId?: string }
      | null

    throw new ApiError(
      maybeError?.message ?? `Request failed with HTTP ${response.status}`,
      response.status,
      maybeError?.correlationId,
    )
  }

  return (await response.json()) as TResponse
}

export function buildCommandHeaders(expectedVersion?: number) {
  const correlationId = `corr-${crypto.randomUUID()}`
  const headers: Record<string, string> = {
    'X-Correlation-Id': correlationId,
    'Idempotency-Key': crypto.randomUUID(),
  }

  if (expectedVersion !== undefined) {
    headers['If-Match'] = `"${expectedVersion}"`
  }

  return headers
}
