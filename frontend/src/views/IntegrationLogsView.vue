<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ChevronDown, ChevronRight, Search } from 'lucide-vue-next'
import PaginationBar from '@/components/PaginationBar.vue'
import { extractErrorMessage, http } from '@/lib/http'
import { formatDateTime } from '@/lib/format'
import type { ApiResponse, IntegrationLog, PageResponse } from '@/types/api'

const logs = ref<IntegrationLog[]>([])
const page = ref(1)
const totalPages = ref(1)
const total = ref(0)
const search = ref('')
const statusFilter = ref('')
const eventTypeFilter = ref('')
const expandedId = ref<number | null>(null)
const loading = ref(false)
const error = ref('')

async function fetchLogs(targetPage = 1) {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get<ApiResponse<PageResponse<IntegrationLog>>>('/api/admin/integration-logs', {
      params: {
        search: search.value.trim() || undefined,
        status: statusFilter.value || undefined,
        event_type: eventTypeFilter.value || undefined,
        page: targetPage,
        per_page: 15,
      },
    })
    const data = res.data.data
    logs.value = data.items
    page.value = data.page
    totalPages.value = data.total_pages
    total.value = data.total
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load integration logs')
  } finally {
    loading.value = false
  }
}

function toggleExpand(id: number) {
  expandedId.value = expandedId.value === id ? null : id
}

onMounted(() => fetchLogs(1))
</script>

<template>
  <div class="space-y-5">
    <div>
      <h1 class="text-2xl font-bold text-slate-900">Integration Logs</h1>
      <p class="text-sm text-slate-500">Audit trail of domain events and webhook delivery telemetry.</p>
    </div>

    <form
      class="bg-white rounded-xl border border-slate-200 p-4 flex flex-col sm:flex-row gap-3"
      @submit.prevent="fetchLogs(1)"
    >
      <div class="relative flex-1">
        <Search class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          v-model="search"
          type="text"
          placeholder="Search reference ID, target, or event type..."
          class="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
        />
      </div>
      <select
        v-model="eventTypeFilter"
        class="px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white"
        @change="fetchLogs(1)"
      >
        <option value="">All Events</option>
        <option value="order.status_changed">order.status_changed</option>
        <option value="product.updated">product.updated</option>
        <option value="webhook.dispatched">webhook.dispatched</option>
        <option value="webhook.failed">webhook.failed</option>
      </select>
      <select
        v-model="statusFilter"
        class="px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white"
        @change="fetchLogs(1)"
      >
        <option value="">All Status</option>
        <option value="success">Success</option>
        <option value="failed">Failed</option>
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
              <th class="px-4 py-3 w-8"></th>
              <th class="px-4 py-3">Event</th>
              <th class="px-4 py-3">Reference</th>
              <th class="px-4 py-3">Target</th>
              <th class="px-4 py-3">Status</th>
              <th class="px-4 py-3">Timestamp</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-if="loading">
              <td colspan="6" class="px-5 py-8 text-center text-slate-400">Loading logs...</td>
            </tr>
            <tr v-else-if="logs.length === 0">
              <td colspan="6" class="px-5 py-8 text-center text-slate-400">No integration logs recorded yet.</td>
            </tr>
            <template v-for="entry in logs" :key="entry.id">
              <tr class="hover:bg-slate-50 cursor-pointer" @click="toggleExpand(entry.id)">
                <td class="px-4 py-3 text-slate-400">
                  <ChevronDown v-if="expandedId === entry.id" class="w-4 h-4" />
                  <ChevronRight v-else class="w-4 h-4" />
                </td>
                <td class="px-4 py-3 font-mono text-xs font-semibold text-slate-800">{{ entry.event_type }}</td>
                <td class="px-4 py-3 text-xs text-slate-600">
                  <span class="capitalize">{{ entry.reference_type }}</span>
                  <span class="font-mono ml-1.5 text-slate-500">{{ entry.reference_id.slice(0, 8) }}...</span>
                </td>
                <td class="px-4 py-3 text-xs text-slate-600 truncate max-w-[200px]">{{ entry.target }}</td>
                <td class="px-4 py-3">
                  <span
                    class="inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset capitalize"
                    :class="
                      entry.status === 'success'
                        ? 'bg-emerald-50 text-emerald-700 ring-emerald-600/20'
                        : 'bg-rose-50 text-rose-700 ring-rose-600/20'
                    "
                  >
                    {{ entry.status }}
                  </span>
                </td>
                <td class="px-4 py-3 text-xs text-slate-500">{{ formatDateTime(entry.created_at) }}</td>
              </tr>
              <tr v-if="expandedId === entry.id" class="bg-slate-50/80">
                <td colspan="6" class="px-6 py-4 space-y-3">
                  <div v-if="entry.error_message" class="text-xs text-rose-700 bg-rose-50 p-2.5 rounded-lg border border-rose-200">
                    <strong>Error:</strong> {{ entry.error_message }}
                  </div>
                  <div class="grid grid-cols-1 md:grid-cols-2 gap-3">
                    <div>
                      <p class="text-[11px] font-semibold uppercase text-slate-500 mb-1">Payload</p>
                      <pre class="text-xs font-mono bg-slate-900 text-slate-100 p-3 rounded-lg overflow-x-auto">{{
                        JSON.stringify(entry.payload, null, 2)
                      }}</pre>
                    </div>
                    <div v-if="entry.response">
                      <p class="text-[11px] font-semibold uppercase text-slate-500 mb-1">Response</p>
                      <pre class="text-xs font-mono bg-slate-900 text-slate-100 p-3 rounded-lg overflow-x-auto">{{
                        JSON.stringify(entry.response, null, 2)
                      }}</pre>
                    </div>
                  </div>
                </td>
              </tr>
            </template>
          </tbody>
        </table>
      </div>
      <PaginationBar :page="page" :total-pages="totalPages" :total="total" @change="fetchLogs" />
    </div>
  </div>
</template>
