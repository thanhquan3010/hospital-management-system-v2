import { act, renderHook } from '@testing-library/react'
import { useEventStream } from '@/lib/hooks/useEventStream.ts'

describe('useEventStream', () => {
  afterEach(() => {
    vi.restoreAllMocks()
    vi.unstubAllGlobals()
  })

  it('falls back to polling when the event source errors', () => {
    vi.useFakeTimers()
    const onPoll = vi.fn()

    class MockEventSource {
      onopen: (() => void) | null = null
      onmessage: ((event: MessageEvent<string>) => void) | null = null
      onerror: (() => void) | null = null

      constructor() {
        setTimeout(() => this.onerror?.(), 0)
      }

      close() {}
    }

    vi.stubGlobal('EventSource', MockEventSource)

    const { result } = renderHook(() =>
      useEventStream({
        url: '/api/v1/encounters/stream',
        pollIntervalMs: 1_000,
        onPoll,
      }),
    )

    act(() => {
      vi.runOnlyPendingTimers()
      vi.advanceTimersByTime(1_100)
    })

    expect(result.current.status).toBe('polling')
    expect(onPoll).toHaveBeenCalledTimes(1)
    vi.useRealTimers()
  })
})
