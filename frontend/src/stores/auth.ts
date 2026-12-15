import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { getStoredToken, http, setStoredToken } from '@/lib/http'
import type { AdminUser, ApiResponse, LoginResponse } from '@/types/api'

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string | null>(getStoredToken())
  const user = ref<AdminUser | null>(null)
  const initialized = ref(false)

  const isAuthenticated = computed(() => Boolean(token.value))
  const isDemoAdmin = computed(() => Boolean(user.value?.is_demo))

  async function loginWithDemo(email: string, password: string): Promise<void> {
    const res = await http.post<ApiResponse<LoginResponse>>('/api/admin/login', {
      email,
      password,
    })
    applyLogin(res.data.data)
  }

  async function loginWithSupabase(accessToken: string): Promise<void> {
    const res = await http.post<ApiResponse<LoginResponse>>('/api/admin/login/supabase', {
      access_token: accessToken,
    })
    applyLogin(res.data.data)
  }

  function applyLogin(data: LoginResponse): void {
    token.value = data.access_token
    user.value = data.user
    initialized.value = true
    setStoredToken(data.access_token)
  }

  async function fetchMe(): Promise<AdminUser | null> {
    if (!token.value) {
      user.value = null
      initialized.value = true
      return null
    }
    try {
      const res = await http.get<ApiResponse<AdminUser>>('/api/admin/me')
      user.value = res.data.data
      initialized.value = true
      return user.value
    } catch {
      clearSession()
      return null
    }
  }

  async function logout(): Promise<void> {
    try {
      if (token.value) {
        await http.post('/api/admin/logout')
      }
    } catch {
      // Stateless JWT logout; clear client session regardless
    } finally {
      clearSession()
    }
  }

  function clearSession(): void {
    token.value = null
    user.value = null
    initialized.value = true
    setStoredToken(null)
  }

  return {
    token,
    user,
    initialized,
    isAuthenticated,
    isDemoAdmin,
    loginWithDemo,
    loginWithSupabase,
    fetchMe,
    logout,
    clearSession,
  }
})
