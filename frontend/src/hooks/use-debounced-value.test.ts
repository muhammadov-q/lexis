import { act, renderHook } from '@testing-library/react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useDebouncedValue } from './use-debounced-value'

beforeEach(() => {
  vi.useFakeTimers()
})

afterEach(() => {
  vi.useRealTimers()
})

describe('useDebouncedValue', () => {
  it('passes the value on once it stops changing', () => {
    const { result, rerender } = renderHook(({ value }) => useDebouncedValue(value, 200), {
      initialProps: { value: 'ε' },
    })

    rerender({ value: 'εσ' })
    act(() => vi.advanceTimersByTime(150))
    rerender({ value: 'εστ' })
    act(() => vi.advanceTimersByTime(150))
    expect(result.current).toBe('ε')

    act(() => vi.advanceTimersByTime(50))
    expect(result.current).toBe('εστ')
  })
})
