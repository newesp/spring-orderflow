import { describe, expect, it } from 'vitest'
import { formatNtd, statusActionLabel, statusBadgeClass } from '@/lib/format'

describe('format helpers', () => {
  it('formats integer NTD currency with commas', () => {
    expect(formatNtd(1680)).toBe('NT$ 1,680')
    expect(formatNtd(0)).toBe('NT$ 0')
    expect(formatNtd(null)).toBe('NT$ 0')
  })

  it('returns semantic badge classes and action labels for order statuses', () => {
    expect(statusBadgeClass('pending')).toContain('amber')
    expect(statusBadgeClass('completed')).toContain('emerald')
    expect(statusBadgeClass('cancelled')).toContain('rose')
    expect(statusActionLabel('processing')).toBe('Mark Processing')
    expect(statusActionLabel('completed')).toBe('Mark Completed')
    expect(statusActionLabel('cancelled')).toBe('Cancel Order')
  })
})
