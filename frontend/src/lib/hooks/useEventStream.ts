import { useEffect, useState } from 'react'

export type EventStreamStatus = 'idle' | 'connecting' | 'live' | 'polling' | 'closed'

interface UseEventStreamOptions {
  url: string
  enabled?: boolean
  pollIntervalMs?: number
  onMessage?: (event: MessageEvent<string>) => void
  onPoll?: () => void
}

export function useEventStream({
  url,
  enabled = true,
  pollIntervalMs = 15_000,
  onMessage,
  onPoll,
}: UseEventStreamOptions) {
  const [status, setStatus] = useState<EventStreamStatus>(() =>
    enabled ? 'connecting' : 'idle',
  )

  useEffect(() => {
    if (!enabled) {
      return undefined
    }

    let eventSource: EventSource | null = null
    let pollHandle: number | null = null

    const startPolling = () => {
      if (pollHandle !== null) {
        return
      }

      setStatus('polling')
      pollHandle = window.setInterval(() => {
        onPoll?.()
      }, pollIntervalMs)
    }

    if ('EventSource' in window) {
      eventSource = new EventSource(url)
      eventSource.onopen = () => setStatus('live')
      eventSource.onmessage = (event) => onMessage?.(event)
      eventSource.onerror = () => {
        eventSource?.close()
        startPolling()
      }
    } else {
      startPolling()
    }

    return () => {
      eventSource?.close()
      if (pollHandle !== null) {
        window.clearInterval(pollHandle)
      }
    }
  }, [enabled, onMessage, onPoll, pollIntervalMs, url])

  return { status: enabled ? status : 'idle' }
}
