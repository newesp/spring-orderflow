<script setup lang="ts">
import { ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  Activity,
  LayoutDashboard,
  LogOut,
  Menu,
  Package,
  ShieldAlert,
  ShoppingCart,
  Users,
  X,
} from 'lucide-vue-next'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const mobileMenuOpen = ref(false)

const navItems = [
  { name: 'dashboard', label: 'Dashboard', to: '/', icon: LayoutDashboard },
  { name: 'products', label: 'Products', to: '/products', icon: Package },
  { name: 'orders', label: 'Orders', to: '/orders', icon: ShoppingCart },
  { name: 'customers', label: 'Customers', to: '/customers', icon: Users },
  { name: 'integration-logs', label: 'Integration Logs', to: '/integration-logs', icon: Activity },
]

function isActive(to: string): boolean {
  if (to === '/') return route.path === '/'
  return route.path.startsWith(to)
}

async function handleLogout() {
  await auth.logout()
  router.push({ name: 'login' })
}
</script>

<template>
  <div class="min-h-screen bg-slate-50 flex">
    <!-- Desktop Sidebar -->
    <aside class="hidden lg:flex lg:flex-col lg:w-64 bg-slate-900 text-slate-100 shrink-0">
      <div class="h-16 flex items-center gap-2.5 px-6 border-b border-slate-800">
        <div class="h-8 w-8 rounded-lg bg-indigo-500 flex items-center justify-center font-bold text-white">
          OF
        </div>
        <div>
          <p class="text-sm font-semibold tracking-tight text-white">OrderFlow Admin</p>
          <p class="text-[11px] text-slate-400">Spring Boot 3 + Vue 3</p>
        </div>
      </div>

      <nav class="flex-1 px-3 py-4 space-y-1">
        <RouterLink
          v-for="item in navItems"
          :key="item.name"
          :to="item.to"
          class="flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium transition-colors"
          :class="
            isActive(item.to)
              ? 'bg-indigo-600 text-white'
              : 'text-slate-300 hover:bg-slate-800 hover:text-white'
          "
        >
          <component :is="item.icon" class="w-4 h-4 shrink-0" />
          {{ item.label }}
        </RouterLink>
      </nav>

      <div class="p-4 border-t border-slate-800">
        <div class="mb-3">
          <p class="text-xs font-medium text-white truncate">{{ auth.user?.name || 'Admin' }}</p>
          <p class="text-[11px] text-slate-400 truncate">{{ auth.user?.email }}</p>
          <span
            v-if="auth.isDemoAdmin"
            class="mt-1.5 inline-flex items-center gap-1 rounded-full bg-amber-500/15 px-2 py-0.5 text-[11px] font-medium text-amber-300 ring-1 ring-inset ring-amber-400/30"
          >
            <ShieldAlert class="w-3 h-3" /> Demo Mode
          </span>
        </div>
        <button
          type="button"
          class="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-lg text-xs font-medium bg-slate-800 text-slate-200 hover:bg-slate-700 transition-colors cursor-pointer"
          @click="handleLogout"
        >
          <LogOut class="w-3.5 h-3.5" />
          Sign Out
        </button>
      </div>
    </aside>

    <!-- Mobile Drawer -->
    <div v-if="mobileMenuOpen" class="fixed inset-0 z-50 lg:hidden flex">
      <div class="fixed inset-0 bg-slate-900/60" @click="mobileMenuOpen = false" />
      <aside class="relative w-64 max-w-xs bg-slate-900 text-slate-100 flex flex-col z-10">
        <div class="h-16 flex items-center justify-between px-5 border-b border-slate-800">
          <span class="font-semibold text-white">OrderFlow Admin</span>
          <button type="button" class="text-slate-400 hover:text-white" @click="mobileMenuOpen = false">
            <X class="w-5 h-5" />
          </button>
        </div>
        <nav class="flex-1 px-3 py-4 space-y-1">
          <RouterLink
            v-for="item in navItems"
            :key="item.name"
            :to="item.to"
            class="flex items-center gap-3 px-3 py-2.5 rounded-lg text-sm font-medium"
            :class="isActive(item.to) ? 'bg-indigo-600 text-white' : 'text-slate-300 hover:bg-slate-800'"
            @click="mobileMenuOpen = false"
          >
            <component :is="item.icon" class="w-4 h-4" />
            {{ item.label }}
          </RouterLink>
        </nav>
        <div class="p-4 border-t border-slate-800">
          <button
            type="button"
            class="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-lg text-xs font-medium bg-slate-800 text-slate-200"
            @click="handleLogout"
          >
            <LogOut class="w-3.5 h-3.5" />
            Sign Out
          </button>
        </div>
      </aside>
    </div>

    <!-- Main Content -->
    <div class="flex-1 flex flex-col min-w-0">
      <header class="h-16 bg-white border-b border-slate-200 px-4 lg:px-8 flex items-center justify-between">
        <div class="flex items-center gap-3">
          <button
            type="button"
            class="lg:hidden p-2 rounded-lg text-slate-600 hover:bg-slate-100"
            @click="mobileMenuOpen = true"
          >
            <Menu class="w-5 h-5" />
          </button>
          <span class="text-sm font-medium text-slate-600 capitalize">
            {{ String(route.name || 'dashboard').replace('-', ' ') }}
          </span>
        </div>

        <div
          v-if="auth.isDemoAdmin"
          class="hidden sm:flex items-center gap-1.5 text-xs text-amber-700 bg-amber-50 border border-amber-200 px-3 py-1 rounded-full"
        >
          <ShieldAlert class="w-3.5 h-3.5" />
          Demo Admin: destructive delete operations are blocked
        </div>
      </header>

      <main class="flex-1 p-4 lg:p-8 max-w-7xl w-full mx-auto">
        <RouterView />
      </main>
    </div>
  </div>
</template>
