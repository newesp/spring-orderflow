<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { ArrowLeft } from 'lucide-vue-next'
import { extractErrorMessage, http } from '@/lib/http'
import { formatDateTime, formatNtd, statusBadgeClass } from '@/lib/format'
import type { ApiResponse, CustomerDetail } from '@/types/api'

const route = useRoute()
const customer = ref<CustomerDetail | null>(null)
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  try {
    const res = await http.get<ApiResponse<CustomerDetail>>(`/api/admin/customers/${route.params.id}`)
    customer.value = res.data.data
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load customer')
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="space-y-5">
    <RouterLink
      to="/customers"
      class="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900"
    >
      <ArrowLeft class="w-4 h-4" /> Back to Customers
    </RouterLink>

    <div v-if="error" class="rounded-lg bg-rose-50 border border-rose-200 px-4 py-3 text-sm text-rose-700">
      {{ error }}
    </div>

    <div v-if="loading" class="h-40 bg-white rounded-xl border border-slate-200 animate-pulse" />

    <template v-else-if="customer">
      <div class="bg-white rounded-xl border border-slate-200 p-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 class="text-xl font-bold text-slate-900">{{ customer.display_name || 'Customer' }}</h1>
          <p class="text-sm text-slate-500">{{ customer.email || customer.id }}</p>
          <p class="mt-1 text-xs text-slate-400">Joined {{ formatDateTime(customer.created_at) }}</p>
        </div>
        <div class="flex gap-6">
          <div>
            <p class="text-xs text-slate-500">Orders</p>
            <p class="text-xl font-bold text-slate-900">{{ customer.orders_count }}</p>
          </div>
          <div>
            <p class="text-xs text-slate-500">Lifetime Value</p>
            <p class="text-xl font-bold text-emerald-700">{{ customer.formatted_total_spent }}</p>
          </div>
        </div>
      </div>

      <div class="bg-white rounded-xl border border-slate-200 overflow-hidden">
        <div class="px-5 py-4 border-b border-slate-200">
          <h2 class="text-sm font-semibold text-slate-900">Order History</h2>
        </div>
        <div class="overflow-x-auto">
          <table class="min-w-full divide-y divide-slate-200 text-sm">
            <thead class="bg-slate-50 text-left text-xs font-medium text-slate-500 uppercase">
              <tr>
                <th class="px-5 py-3">Order ID</th>
                <th class="px-5 py-3">Status</th>
                <th class="px-5 py-3 text-right">Total</th>
                <th class="px-5 py-3">Created</th>
                <th class="px-5 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              <tr v-for="order in customer.orders" :key="order.id" class="hover:bg-slate-50">
                <td class="px-5 py-3.5 font-mono text-xs text-slate-700">{{ order.id.slice(0, 8) }}...</td>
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
              <tr v-if="customer.orders.length === 0">
                <td colspan="5" class="px-5 py-6 text-center text-slate-400">No orders yet.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </template>
  </div>
</template>
