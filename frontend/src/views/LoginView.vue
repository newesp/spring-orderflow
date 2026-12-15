<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { KeyRound, Lock, Mail } from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'
import { extractErrorMessage, http } from '@/lib/http'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const mode = ref<'demo' | 'supabase'>('demo')
const email = ref('demo@example.com')
const password = ref('demo1234')
const supabaseToken = ref('')
const loading = ref(false)
const slowColdStart = ref(false)
const errorMessage = ref('')

// Pre-warm Render free tier instance as soon as the login page opens
onMounted(() => {
  http.get('/actuator/health', { timeout: 120000 }).catch(() => {
    // Ignore errors; login request will surface any real connectivity problem
  })
})

async function handleSubmit() {
  errorMessage.value = ''
  loading.value = true
  slowColdStart.value = false
  const coldStartTimer = window.setTimeout(() => {
    slowColdStart.value = true
  }, 4000)
  try {
    if (mode.value === 'demo') {
      await auth.loginWithDemo(email.value.trim(), password.value)
    } else {
      await auth.loginWithSupabase(supabaseToken.value.trim())
    }
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.push(redirect)
  } catch (err) {
    errorMessage.value = extractErrorMessage(err, 'Authentication failed')
  } finally {
    window.clearTimeout(coldStartTimer)
    loading.value = false
    slowColdStart.value = false
  }
}
</script>

<template>
  <div class="min-h-screen flex items-center justify-center bg-slate-100 px-4">
    <div class="w-full max-w-md bg-white rounded-2xl shadow-sm border border-slate-200 p-8">
      <div class="flex items-center gap-3 mb-6">
        <div class="h-10 w-10 rounded-xl bg-indigo-600 text-white flex items-center justify-center font-bold text-lg">
          OF
        </div>
        <div>
          <h1 class="text-xl font-bold text-slate-900">OrderFlow Admin</h1>
          <p class="text-xs text-slate-500">Spring Boot 3 JWT + Vue 3 Management Console</p>
        </div>
      </div>

      <!-- Mode Switcher -->
      <div class="grid grid-cols-2 gap-1 p-1 bg-slate-100 rounded-lg mb-6 text-xs font-medium">
        <button
          type="button"
          class="py-2 rounded-md transition-colors cursor-pointer"
          :class="mode === 'demo' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
          @click="mode = 'demo'; errorMessage = ''"
        >
          Demo Admin
        </button>
        <button
          type="button"
          class="py-2 rounded-md transition-colors cursor-pointer"
          :class="mode === 'supabase' ? 'bg-white text-slate-900 shadow-xs' : 'text-slate-600 hover:text-slate-900'"
          @click="mode = 'supabase'; errorMessage = ''"
        >
          Supabase Token
        </button>
      </div>

      <div
        v-if="errorMessage"
        class="mb-4 rounded-lg bg-rose-50 border border-rose-200 px-3.5 py-2.5 text-sm text-rose-700"
      >
        {{ errorMessage }}
      </div>

      <form class="space-y-4" @submit.prevent="handleSubmit">
        <template v-if="mode === 'demo'">
          <div>
            <label class="block text-xs font-medium text-slate-700 mb-1.5">Email</label>
            <div class="relative">
              <Mail class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                v-model="email"
                type="email"
                required
                class="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
              />
            </div>
          </div>

          <div>
            <label class="block text-xs font-medium text-slate-700 mb-1.5">Password</label>
            <div class="relative">
              <Lock class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                v-model="password"
                type="password"
                required
                class="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
              />
            </div>
          </div>
        </template>

        <template v-else>
          <div>
            <label class="block text-xs font-medium text-slate-700 mb-1.5">Supabase Access Token (JWT)</label>
            <div class="relative">
              <KeyRound class="w-4 h-4 text-slate-400 absolute left-3 top-3" />
              <textarea
                v-model="supabaseToken"
                rows="4"
                required
                placeholder="Paste Supabase session access_token (verified via JWKS)"
                class="w-full pl-9 pr-3 py-2 text-xs font-mono border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
              />
            </div>
          </div>
        </template>

        <button
          type="submit"
          :disabled="loading"
          class="w-full py-2.5 px-4 rounded-lg bg-indigo-600 text-white text-sm font-semibold hover:bg-indigo-700 disabled:opacity-50 transition-colors cursor-pointer"
        >
          {{ loading ? 'Signing in...' : 'Sign In' }}
        </button>

        <p
          v-if="slowColdStart"
          class="text-center text-xs text-amber-700 bg-amber-50 border border-amber-200 rounded-lg px-3 py-2"
        >
          Waking up Spring Boot on Render Free tier... first request after idle can take 30–60s.
        </p>
      </form>

      <p v-if="mode === 'demo'" class="mt-5 text-center text-xs text-slate-500">
        Default local demo: <code class="bg-slate-100 px-1.5 py-0.5 rounded">demo@example.com</code> /
        <code class="bg-slate-100 px-1.5 py-0.5 rounded">demo1234</code>
      </p>
    </div>
  </div>
</template>
