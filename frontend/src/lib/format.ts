import type { OrderStatus } from '@/types/api'

export function formatNtd(amount: number | null | undefined): string {
  const safe = typeof amount === 'number' && !Number.isNaN(amount) ? amount : 0
  return `NT$ ${new Intl.NumberFormat('en-US').format(safe)}`
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return '—'
  const date = new Date(iso)
  if (Number.isNaN(date.getTime())) return iso
  return new Intl.DateTimeFormat('zh-TW', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(date)
}

export function statusBadgeClass(status: OrderStatus | string): string {
  switch (status) {
    case 'pending':
      return 'bg-amber-50 text-amber-700 ring-amber-600/20'
    case 'processing':
      return 'bg-blue-50 text-blue-700 ring-blue-600/20'
    case 'received':
      return 'bg-indigo-50 text-indigo-700 ring-indigo-600/20'
    case 'completed':
      return 'bg-emerald-50 text-emerald-700 ring-emerald-600/20'
    case 'cancelled':
      return 'bg-rose-50 text-rose-700 ring-rose-600/20'
    default:
      return 'bg-slate-100 text-slate-700 ring-slate-600/20'
  }
}

export function statusActionLabel(status: OrderStatus): string {
  switch (status) {
    case 'processing':
      return 'Mark Processing'
    case 'completed':
      return 'Mark Completed'
    case 'cancelled':
      return 'Cancel Order'
    default:
      return `Set ${status}`
  }
}
