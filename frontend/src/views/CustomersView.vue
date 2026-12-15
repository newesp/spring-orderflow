<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { Search } from 'lucide-vue-next'
import PaginationBar from '@/components/PaginationBar.vue'
import { extractErrorMessage, http } from '@/lib/http'
import { formatDateTime } from '@/lib/format'
import type { ApiResponse, CustomerSummary, PageResponse } from '@/types/api'

const customers = ref<CustomerSummary[]>([])
const page = ref(1)
const totalPages = ref(1)
const total = ref(0)
const search = ref('')
const loading = ref(false)
const error = ref('')

async function fetchCustomers(targetPage = 1) {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get<ApiResponse<PageResponse<CustomerSummary>>>('/api/admin/customers', {
      params: {
        search: search.value.trim() || undefined,
        page: targetPage,
        per_page: 10,
      },
    })
    const data = res.data.data
    customers.value = data.items
    page.value = data.page
    totalPages.value = data.total_pages
    total.value = data.total
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load customers')
  } finally {
    loading.value = false
  }
}

onMounted(() => fetchCustomers(1))
</script>

<template>
  <div class="space-y-5">
    <div>
      <h1 class="text-2xl font-bold text-slate-900">Customers</h1>
      <p class="text-sm text-slate-500">Customer intelligence aggregated from admin_customer_view with LTV.</p>
    </div>

    <form
      class="bg-white rounded-xl border border-slate-200 p-4 flex flex-col sm:flex-row gap-3"
      @submit.prevent="fetchCustomers(1)"
    >
      <div class="relative flex-1">
        <Search class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          v-model="search"
          type="text"
          placeholder="Search by display name or email..."
          class="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
        />
      </div>
      <button
        type="submit"
        class="px-4 py-2 text-sm font-medium rounded-lg bg-slate-900 text-white hover:bg-slate-800 cursor-pointer"
      >
        Search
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
              <th class="px-5 py-3">Customer</th>
              <th class="px-5 py-3">Role</th>
              <th class="px-5 py-3 text-right">Orders</th>
              <th class="px-5 py-3 text-right">Lifetime Value (LTV)</th>
              <th class="px-5 py-3">Joined</th>
              <th class="px-5 py-3 text-right">Action</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-if="loading">
              <td colspan="6" class="px-5 py-8 text-center text-slate-400">Loading customers...</td>
            </tr>
            <tr v-else-if="customers.length === 0">
              <td colspan="6" class="px-5 py-8 text-center text-slate-400">No customers found.</td>
            </tr>
            <tr v-for="c in customers" :key="c.id" class="hover:bg-slate-50">
              <td class="px-5 py-3.5">
                <p class="font-medium text-slate-900">{{ c.display_name || '—' }}</p>
                <p class="text-xs text-slate-500">{{ c.email || c.id }}</p>
              </td>
              <td class="px-5 py-3.5">
                <span class="inline-flex rounded-full bg-slate-100 px-2.5 py-0.5 text-xs font-medium text-slate-700 capitalize">
                  {{ c.role }}
                </span>
              </td>
              <td class="px-5 py-3.5 text-right text-slate-700">{{ c.orders_count }}</td>
              <td class="px-5 py-3.5 text-right font-semibold text-emerald-700">{{ c.formatted_total_spent }}</td>
              <td class="px-5 py-3.5 text-xs text-slate-500">{{ formatDateTime(c.created_at) }}</td>
              <td class="px-5 py-3.5 text-right">
                <RouterLink
                  :to="`/customers/${c.id}`"
                  class="text-xs font-medium text-indigo-600 hover:text-indigo-800"
                >
                  View Profile
                </RouterLink>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar :page="page" :total-pages="totalPages" :total="total" @change="fetchCustomers" />
    </div>
  </div>
</template>
