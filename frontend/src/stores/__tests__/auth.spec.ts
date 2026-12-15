import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import { useAuthStore } from '@/stores/auth'
import { http } from '@/lib/http'

vi.mock('@/lib/http', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/lib/http')>()
  return {
    ...actual,
    http: {
      post: vi.fn(),
      get: vi.fn(),
    },
  }
})

// Minimal localStorage stub for node test environment
const storage = new Map<string, string>()
vi.stubGlobal('localStorage', {
  getItem: (key: string) => storage.get(key) ?? null,
  setItem: (key: string, value: string) => { storage.set(key, value) },
  removeItem: (key: string) => { storage.delete(key) },
  clear: () => { storage.clear() },
})

describe('useAuthStore', () => {
  beforeEach(() => {
    storage.clear()
    setActivePinia(createPinia())
    vi.clearAllMocks()
  })

  it('stores JWT token and user after demo login', async () => {
    vi.mocked(http.post).mockResolvedValueOnce({
      data: {
        success: true,
        data: {
          access_token: 'jwt-abc-123',
          token_type: 'Bearer',
          expires_in: 86400,
          user: {
            id: 'demo-admin-session',
            email: 'demo@example.com',
            name: 'Demo Administrator',
            role: 'admin',
            is_demo: true,
          },
        },
      },
    })

    const auth = useAuthStore()
    await auth.loginWithDemo('demo@example.com', 'demo1234')

    expect(auth.isAuthenticated).toBe(true)
    expect(auth.isDemoAdmin).toBe(true)
    expect(auth.token).toBe('jwt-abc-123')
    expect(storage.get('orderflow_admin_token')).toBe('jwt-abc-123')
  })

  it('clears token and user on logout', async () => {
    vi.mocked(http.post).mockResolvedValueOnce({ data: { success: true } })
    storage.set('orderflow_admin_token', 'existing-token')

    const auth = useAuthStore()
    await auth.logout()

    expect(auth.isAuthenticated).toBe(false)
    expect(auth.user).toBeNull()
    expect(storage.get('orderflow_admin_token')).toBeUndefined()
  })
})
