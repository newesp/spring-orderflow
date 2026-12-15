<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { Search } from 'lucide-vue-next'
import PaginationBar from '@/components/PaginationBar.vue'
import { extractErrorMessage, http } from '@/lib/http'
import { formatDateTime, formatNtd, statusBadgeClass } from '@/lib/format'
import type { ApiResponse, Order, PageResponse } from '@/types/api'

const orders = ref<Order[]>([])
const page = ref(1)
const totalPages = ref(1)
const total = ref(0)
const search = ref('')
const statusFilter = ref('')
const loading = ref(false)
const error = ref('')

async function fetchOrders(targetPage = 1) {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get<ApiResponse<PageResponse<Order>>>('/api/admin/orders', {
      params: {
        search: search.value.trim() || undefined,
        status: statusFilter.value || undefined,
        page: targetPage,
        per_page: 10,
      },
    })
    const data = res.data.data
    orders.value = data.items
    page.value = data.page
    totalPages.value = data.total_pages
    total.value = data.total
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load orders')
  } finally {
    loading.value = false
  }
}

onMounted(() => fetchOrders(1))
</script>

<template>
  <div class="space-y-5">
    <div>
      <h1 class="text-2xl font-bold text-slate-900">Orders</h1>
      <p class="text-sm text-slate-500">Track order snapshots and advance fulfillment states.</p>
    </div>

    <form
      class="bg-white rounded-xl border border-slate-200 p-4 flex flex-col sm:flex-row gap-3"
      @submit.prevent="fetchOrders(1)"
    >
      <div class="relative flex-1">
        <Search class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          v-model="search"
          type="text"
          placeholder="Search by order ID, customer name, or email..."
          class="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
        />
      </div>
      <select
        v-model="statusFilter"
        class="px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
        @change="fetchOrders(1)"
      >
        <option value="">All Status</option>
        <option value="pending">Pending</option>
        <option value="processing">Processing</option>
        <option value="received">Received</option>
        <option value="completed">Completed</option>
        <option value="cancelled">Cancelled</option>
      </select>
      <button
        type="submit"
        class="px-4 py-2 text-sm font-medium rounded-lg bg-slate-900 text-white hover:bg-slate-800 cursor-pointer"
      >
        Filter
      </button>
    </form>

    <div v-if="error" class="rounded-lg bg-rose-50 border border-rose-200 px-4 py-3 text-sm text-rose-700">
      {{ error }}
    </div>

    <div class="bg-white rounded-xl border border-slate-200 overflow-hidden">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs font-medium text-slate-500 uppercase">
            <tr>
              <th class="px-5 py-3">Order ID</th>
              <th class="px-5 py-3">Customer</th>
              <th class="px-5 py-3">Status</th>
              <th class="px-5 py-3 text-right">Items</th>
              <th class="px-5 py-3 text-right">Total</th>
              <th class="px-5 py-3">Created</th>
              <th class="px-5 py-3 text-right">Action</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-if="loading">
              <td colspan="7" class="px-5 py-8 text-center text-slate-400">Loading orders...</td>
            </tr>
            <tr v-else-if="orders.length === 0">
              <td colspan="7" class="px-5 py-8 text-center text-slate-400">No orders found.</td>
            </tr>
            <tr v-for="order in orders" :key="order.id" class="hover:bg-slate-50">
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
              <td class="px-5 py-3.5 text-right text-slate-600">{{ order.order_items.length }}</td>
              <td class="px-5 py-3.5 text-right font-semibold text-slate-900">{{ formatNtd(order.total) }}</td>
              <td class="px-5 py-3.5 text-xs text-slate-500">{{ formatDateTime(order.created_at) }}</td>
              <td class="px-5 py-3.5 text-right">
                <RouterLink
                  :to="`/orders/${order.id}`"
                  class="text-xs font-medium text-indigo-600 hover:text-indigo-800"
                >
                  View Details
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar :page="page" :total-pages="totalPages" :total="total" @change="fetchOrders" />
    </div>
  </div>
</template>
