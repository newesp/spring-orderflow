<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { ArrowLeft } from 'lucide-vue-next'
import { extractErrorMessage, http } from '@/lib/http'
import { formatDateTime, formatNtd, statusActionLabel, statusBadgeClass } from '@/lib/format'
import type { ApiResponse, Order, OrderStatus } from '@/types/api'

const route = useRoute()
const order = ref<Order | null>(null)
const loading = ref(true)
const updating = ref(false)
const error = ref('')
const feedback = ref('')

async function loadOrder() {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get<ApiResponse<Order>>(`/api/admin/orders/${route.params.id}`)
    order.value = res.data.data
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load order')
  } finally {
    loading.value = false
  }
}

async function transitionTo(nextStatus: OrderStatus) {
  if (!order.value) return
  updating.value = true
  error.value = ''
  feedback.value = ''
  try {
    const res = await http.patch<ApiResponse<Order>>(`/api/admin/orders/${order.value.id}/status`, {
      status: nextStatus,
    })
    order.value = res.data.data
    feedback.value = res.data.message || `Order status updated to ${nextStatus}.`
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to update order status')
  } finally {
    updating.value = false
  }
}

onMounted(loadOrder)
</script>

<template>
  <div class="space-y-5">
    <RouterLink
      to="/orders"
      class="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900"
    >
      <ArrowLeft class="w-4 h-4" /> Back to Orders
    </RouterLink>

    <div v-if="feedback" class="rounded-lg bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-800">
      {{ feedback }}
    </div>
    <div v-if="error" class="rounded-lg bg-rose-50 border border-rose-200 px-4 py-3 text-sm text-rose-700">
      {{ error }}
    </div>

    <div v-if="loading" class="h-48 bg-white rounded-xl border border-slate-200 animate-pulse" />

    <template v-else-if="order">
      <div class="bg-white rounded-xl border border-slate-200 p-6 space-y-5">
        <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 border-b border-slate-200 pb-5">
          <div>
            <p class="text-xs font-mono text-slate-500">{{ order.id }}</p>
            <h1 class="mt-1 text-xl font-bold text-slate-900">
              {{ order.customer_name || 'Customer' }}
              <span class="text-sm font-normal text-slate-500">({{ order.customer_email || order.user_id }})</span>
            </h1>
            <p class="mt-1 text-xs text-slate-400">Created {{ formatDateTime(order.created_at) }}</p>
          </div>

          <div class="flex items-center gap-3">
            <span
              class="inline-flex items-center rounded-full px-3 py-1 text-xs font-semibold ring-1 ring-inset capitalize"
              :class="statusBadgeClass(order.status)"
            >
              {{ order.status }}
            </span>
            <span class="text-xl font-bold text-slate-900">{{ formatNtd(order.total) }}</span>
          </div>
        </div>

        <!-- Directional State Machine Controls -->
        <div>
          <h2 class="text-xs font-semibold uppercase tracking-wide text-slate-500 mb-2.5">
            Allowed Lifecycle Transitions
          </h2>
          <div v-if="order.allowed_next_statuses.length > 0" class="flex flex-wrap gap-2.5">
            <button
              v-for="nextStatus in order.allowed_next_statuses"
              :key="nextStatus"
              type="button"
              :disabled="updating"
              class="px-4 py-2 rounded-lg text-sm font-semibold transition-colors cursor-pointer disabled:opacity-50"
              :class="
                nextStatus === 'cancelled'
                  ? 'bg-rose-600 text-white hover:bg-rose-700'
                  : 'bg-indigo-600 text-white hover:bg-indigo-700'
              "
              @click="transitionTo(nextStatus)"
            >
              {{ statusActionLabel(nextStatus) }}
            </button>
          </div>
          <p v-else class="text-sm text-slate-500">
            No further admin transitions available from <strong class="capitalize">{{ order.status }}</strong>.
            <span v-if="order.status === 'processing'" class="text-xs text-slate-400 block mt-0.5">
              (Customer receipt confirmation transitions processing → received on Storefront.)
            </span>
          </p>
        </div>
      </div>

      <!-- Order Items Snapshot -->
      <div class="bg-white rounded-xl border border-slate-200 overflow-hidden">
        <div class="px-5 py-4 border-b border-slate-200">
          <h2 class="text-sm font-semibold text-slate-900">Order Items Snapshot</h2>
        </div>
        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs font-medium text-slate-500 uppercase">
              <tr>
                <th class="px-5 py-3">Product Name</th>
                <th class="px-5 py-3 text-right">Unit Price</th>
                <th class="px-5 py-3 text-right">Qty</th>
                <th class="px-5 py-3 text-right">Line Total</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="item in order.order_items" :key="item.id">
                <td class="px-5 py-3.5 font-medium text-slate-900">{{ item.product_name }}</td>
                <td class="px-5 py-3.5 text-right text-slate-600">{{ formatNtd(item.unit_price) }}</td>
                <td class="px-5 py-3.5 text-right text-slate-600">{{ item.quantity }}</td>
                <td class="px-5 py-3.5 text-right font-semibold text-slate-900">{{ formatNtd(item.line_total) }}</td>
              </tr>
              <tr v-if="order.order_items.length === 0">
                <td colspan="4" class="px-5 py-6 text-center text-slate-400">No items recorded.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>
  </div>
</template>
