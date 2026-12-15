<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { ArrowRight, DollarSign, Package, ShoppingCart, Users } from 'lucide-vue-next'
import { extractErrorMessage, http } from '@/lib/http'
import { formatDateTime, formatNtd, statusBadgeClass } from '@/lib/format'
import type { ApiResponse, DashboardMetrics } from '@/types/api'

const metrics = ref<DashboardMetrics | null>(null)
const loading = ref(true)
const error = ref('')

async function loadMetrics() {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get<ApiResponse<DashboardMetrics>>('/api/admin/dashboard')
    metrics.value = res.data.data
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load dashboard metrics')
  } finally {
    loading.value = false
  }
}

onMounted(loadMetrics)
</script>

<template>
  <div class="space-y-6">
    <div class="flex items-center justify-between">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Executive Dashboard</h1>
        <p class="text-sm text-slate-500">Real-time catalog, customer, and order fulfillment overview.</p>
      </div>
      <button
        type="button"
        class="px-3.5 py-2 text-sm font-medium rounded-lg border border-slate-300 bg-white text-slate-700 hover:bg-slate-50 cursor-pointer"
        @click="loadMetrics"
      >
        Refresh
      </button>
    </div>

    <div v-if="error" class="rounded-lg bg-rose-50 border border-rose-200 p-4 text-sm text-rose-700">
      {{ error }}
    </div>

    <div v-else-if="loading" class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
      <div v-for="i in 4" :key="i" class="h-28 bg-white rounded-xl border border-slate-200 animate-pulse" />
    </div>

    <template v-else-if="metrics">
      <!-- KPI Cards -->
      <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div class="bg-white rounded-xl border border-slate-200 p-5">
          <div class="flex items-center justify-between text-slate-500 text-xs font-medium">
            <span>Total Gross Revenue</span>
            <DollarSign class="w-4 h-4 text-emerald-600" />
          </div>
          <p class="mt-2 text-2xl font-bold text-slate-900">{{ metrics.formatted_total_revenue }}</p>
          <p class="mt-1 text-xs text-slate-400">Processing, received &amp; completed</p>
        </div>

        <div class="bg-white rounded-xl border border-slate-200 p-5">
          <div class="flex items-center justify-between text-slate-500 text-xs font-medium">
            <span>Pending Orders</span>
            <ShoppingCart class="w-4 h-4 text-amber-600" />
          </div>
          <p class="mt-2 text-2xl font-bold text-slate-900">{{ metrics.pending_orders }}</p>
          <p class="mt-1 text-xs text-slate-400">Out of {{ metrics.total_orders }} total orders</p>
        </div>

        <div class="bg-white rounded-xl border border-slate-200 p-5">
          <div class="flex items-center justify-between text-slate-500 text-xs font-medium">
            <span>Active Products</span>
            <Package class="w-4 h-4 text-indigo-600" />
          </div>
          <p class="mt-2 text-2xl font-bold text-slate-900">{{ metrics.active_products }}</p>
          <p class="mt-1 text-xs text-slate-400">Out of {{ metrics.total_products }} total products</p>
        </div>

        <div class="bg-white rounded-xl border border-slate-200 p-5">
          <div class="flex items-center justify-between text-slate-500 text-xs font-medium">
            <span>Total Customers</span>
            <Users class="w-4 h-4 text-sky-600" />
          </div>
          <p class="mt-2 text-2xl font-bold text-slate-900">{{ metrics.total_customers }}</p>
          <p class="mt-1 text-xs text-slate-400">Registered storefront customers</p>
        </div>
      </div>

      <!-- Order Pipeline -->
      <div class="bg-white rounded-xl border border-slate-200 p-5">
        <h2 class="text-sm font-semibold text-slate-900 mb-4">Order Pipeline Breakdown</h2>
        <div class="grid grid-cols-2 sm:grid-cols-5 gap-3">
          <div
            v-for="stage in [
              { key: 'pending', label: 'Pending', count: metrics.pending_orders },
              { key: 'processing', label: 'Processing', count: metrics.processing_orders },
              { key: 'received', label: 'Received', count: metrics.received_orders },
              { key: 'completed', label: 'Completed', count: metrics.completed_orders },
              { key: 'cancelled', label: 'Cancelled', count: metrics.cancelled_orders },
            ]"
            :key="stage.key"
            class="rounded-lg border border-slate-200 p-3.5 text-center"
          >
            <span
              class="inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset capitalize"
              :class="statusBadgeClass(stage.key)"
            >
              {{ stage.label }}
            </span>
            <p class="mt-2 text-xl font-bold text-slate-900">{{ stage.count }}</p>
          </div>
        </div>
      </div>

      <!-- Recent Orders -->
      <div class="bg-white rounded-xl border border-slate-200 overflow-hidden">
        <div class="px-5 py-4 border-b border-slate-200 flex items-center justify-between">
          <h2 class="text-sm font-semibold text-slate-900">Recent Orders</h2>
          <RouterLink
            to="/orders"
            class="inline-flex items-center gap-1 text-xs font-medium text-indigo-600 hover:text-indigo-700"
          >
            View all <ArrowRight class="w-3.5 h-3.5" />
          </RouterLink>
        </div>

        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs font-medium text-slate-500 uppercase">
              <tr>
                <th class="px-5 py-3">Order ID</th>
                <th class="px-5 py-3">Customer</th>
                <th class="px-5 py-3">Status</th>
                <th class="px-5 py-3 text-right">Total</th>
                <th class="px-5 py-3">Created</th>
                <th class="px-5 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="order in metrics.recent_orders" :key="order.id" class="hover:bg-slate-50">
                <td class="px-5 py-3.5 font-mono text-xs text-slate-700">{{ order.id.slice(0, 8) }}...</td>
                <td class="px-5 py-3.5">
                  <p class="font-medium text-slate-900">{{ order.customer_name || 'Unknown' }}</p>
                  <p class="text-xs text-slate-500">{{ order.customer_email || order.user_id }}</p>
                </td>
                <td class="px-5 py-3.5">
                  <span
                    class="inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset capitalize"
                    :class="statusBadgeClass(order.status)"
                  >
                    {{ order.status }}
                  </span>
                </td>
                <td class="px-5 py-3.5 text-right font-semibold text-slate-900">{{ formatNtd(order.total) }}</td>
                <td class="px-5 py-3.5 text-xs text-slate-500">{{ formatDateTime(order.created_at) }}</td>
                <td class="px-5 py-3.5 text-right">
                  <RouterLink
                    :to="`/orders/${order.id}`"
                    class="text-xs font-medium text-indigo-600 hover:text-indigo-800"
                  >
                    Manage
                  </RouterLink>
                </td>
              </tr>
              <tr v-if="metrics.recent_orders.length === 0">
                <td colspan="6" class="px-5 py-8 text-center text-slate-400">No orders yet.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>
  </div>
</template>
