<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Pencil, Plus, Search, Trash2, X } from 'lucide-vue-next'
import PaginationBar from '@/components/PaginationBar.vue'
import { extractErrorMessage, http } from '@/lib/http'
import { formatNtd } from '@/lib/format'
import { useAuthStore } from '@/stores/auth'
import type { ApiResponse, PageResponse, Product, ProductPayload } from '@/types/api'

const auth = useAuthStore()

const products = ref<Product[]>([])
const page = ref(1)
const totalPages = ref(1)
const total = ref(0)
const search = ref('')
const statusFilter = ref('')
const loading = ref(false)
const error = ref('')
const feedback = ref('')

// Modal state
const modalOpen = ref(false)
const editingId = ref<string | null>(null)
const saving = ref(false)
const modalError = ref('')
const form = reactive({
  name: '',
  slug: '',
  description: '',
  price: 0,
  imageUrl: '',
  featured: false,
  active: true,
  isDigital: false,
  digitalFilePath: '',
})

async function fetchProducts(targetPage = 1) {
  loading.value = true
  error.value = ''
  try {
    const res = await http.get<ApiResponse<PageResponse<Product>>>('/api/admin/products', {
      params: {
        search: search.value.trim() || undefined,
        status: statusFilter.value || undefined,
        page: targetPage,
        per_page: 10,
      },
    })
    const data = res.data.data
    products.value = data.items
    page.value = data.page
    totalPages.value = data.total_pages
    total.value = data.total
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to load products')
  } finally {
    loading.value = false
  }
}

function openCreateModal() {
  editingId.value = null
  modalError.value = ''
  form.name = ''
  form.slug = ''
  form.description = ''
  form.price = 0
  form.imageUrl = ''
  form.featured = false
  form.active = true
  form.isDigital = false
  form.digitalFilePath = ''
  modalOpen.value = true
}

function openEditModal(product: Product) {
  editingId.value = product.id
  modalError.value = ''
  form.name = product.name
  form.slug = product.slug
  form.description = product.description || ''
  form.price = product.price
  form.imageUrl = product.image_paths?.[0] || ''
  form.featured = product.featured
  form.active = product.active
  form.isDigital = product.is_digital
  form.digitalFilePath = product.digital_file_path || ''
  modalOpen.value = true
}

async function saveProduct() {
  saving.value = true
  modalError.value = ''
  const payload: ProductPayload = {
    name: form.name.trim(),
    slug: form.slug.trim() || undefined,
    description: form.description,
    price: Number(form.price),
    image_url: form.imageUrl.trim(),
    featured: form.featured,
    active: form.active,
    is_digital: form.isDigital,
    digital_file_path: form.isDigital ? form.digitalFilePath.trim() || null : null,
  }
  try {
    if (editingId.value) {
      await http.put(`/api/admin/products/${editingId.value}`, payload)
      feedback.value = 'Product updated successfully.'
    } else {
      await http.post('/api/admin/products', payload)
      feedback.value = 'Product created successfully.'
    }
    modalOpen.value = false
    await fetchProducts(page.value)
  } catch (err) {
    modalError.value = extractErrorMessage(err, 'Failed to save product')
  } finally {
    saving.value = false
  }
}

async function toggleStatus(product: Product) {
  error.value = ''
  feedback.value = ''
  try {
    const res = await http.patch<ApiResponse<{ id: string; active: boolean }>>(
      `/api/admin/products/${product.id}/status`,
    )
    product.active = res.data.data.active
    feedback.value = `Product "${product.name}" is now ${product.active ? 'active' : 'inactive'}.`
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to toggle product status')
  }
}

async function deleteProduct(product: Product) {
  if (!window.confirm(`Delete product "${product.name}"? This cannot be undone.`)) return
  error.value = ''
  feedback.value = ''
  try {
    await http.delete(`/api/admin/products/${product.id}`)
    feedback.value = `Product "${product.name}" deleted.`
    await fetchProducts(page.value)
  } catch (err) {
    error.value = extractErrorMessage(err, 'Failed to delete product')
  }
}

onMounted(() => fetchProducts(1))
</script>

<template>
  <div class="space-y-5">
    <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Products</h1>
        <p class="text-sm text-slate-500">Manage catalog items, pricing (NTD), and visibility.</p>
      </div>
      <button
        type="button"
        class="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-lg bg-indigo-600 text-white text-sm font-semibold hover:bg-indigo-700 cursor-pointer"
        @click="openCreateModal"
      >
        <Plus class="w-4 h-4" /> New Product
      </button>
    </div>

    <!-- Filters -->
    <form
      class="bg-white rounded-xl border border-slate-200 p-4 flex flex-col sm:flex-row gap-3"
      @submit.prevent="fetchProducts(1)"
    >
      <div class="relative flex-1">
        <Search class="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          v-model="search"
          type="text"
          placeholder="Search by product name or slug..."
          class="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
        />
      </div>
      <select
        v-model="statusFilter"
        class="px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-indigo-500"
        @change="fetchProducts(1)"
      >
        <option value="">All Status</option>
        <option value="active">Active</option>
        <option value="inactive">Inactive</option>
        <option value="featured">Featured</option>
      </select>
      <button
        type="submit"
        class="px-4 py-2 text-sm font-medium rounded-lg bg-slate-900 text-white hover:bg-slate-800 cursor-pointer"
      >
        Filter
      </button>
    </form>

    <div v-if="feedback" class="rounded-lg bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-800">
      {{ feedback }}
    </div>
    <div v-if="error" class="rounded-lg bg-rose-50 border border-rose-200 px-4 py-3 text-sm text-rose-700">
      {{ error }}
    </div>

    <!-- Table -->
    <div class="bg-white rounded-xl border border-slate-200 overflow-hidden">
      <div class="overflow-x-auto">
        <table class="min-w-full divide-y divide-slate-200 text-sm">
          <thead class="bg-slate-50 text-left text-xs font-medium text-slate-500 uppercase">
            <tr>
              <th class="px-5 py-3">Product</th>
              <th class="px-5 py-3 text-right">Price</th>
              <th class="px-5 py-3">Flags</th>
              <th class="px-5 py-3">Active</th>
              <th class="px-5 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-slate-100">
            <tr v-if="loading">
              <td colspan="5" class="px-5 py-8 text-center text-slate-400">Loading products...</td>
            </tr>
            <tr v-else-if="products.length === 0">
              <td colspan="5" class="px-5 py-8 text-center text-slate-400">No products found.</td>
            </tr>
            <tr v-for="product in products" :key="product.id" class="hover:bg-slate-50">
              <td class="px-5 py-3.5">
                <p class="font-medium text-slate-900">{{ product.name }}</p>
                <p class="text-xs font-mono text-slate-500">{{ product.slug }}</p>
              </td>
              <td class="px-5 py-3.5 text-right font-semibold text-slate-900">
                {{ formatNtd(product.price) }}
              </td>
              <td class="px-5 py-3.5 space-x-1.5">
                <span
                  v-if="product.featured"
                  class="inline-flex items-center rounded-full bg-indigo-50 px-2 py-0.5 text-xs font-medium text-indigo-700 ring-1 ring-inset ring-indigo-600/20"
                >
                  Featured
                </span>
                <span
                  v-if="product.is_digital"
                  class="inline-flex items-center rounded-full bg-sky-50 px-2 py-0.5 text-xs font-medium text-sky-700 ring-1 ring-inset ring-sky-600/20"
                >
                  Digital
                </span>
              </td>
              <td class="px-5 py-3.5">
                <button
                  type="button"
                  class="inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ring-1 ring-inset cursor-pointer"
                  :class="
                    product.active
                      ? 'bg-emerald-50 text-emerald-700 ring-emerald-600/20'
                      : 'bg-slate-100 text-slate-600 ring-slate-500/20'
                  "
                  @click="toggleStatus(product)"
                >
                  {{ product.active ? 'Active' : 'Inactive' }}
                </button>
              </td>
              <td class="px-5 py-3.5 text-right">
                <div class="inline-flex items-center gap-2">
                  <button
                    type="button"
                    class="p-1.5 rounded-lg text-slate-600 hover:bg-slate-100 hover:text-indigo-600 cursor-pointer"
                    title="Edit"
                    @click="openEditModal(product)"
                  >
                    <Pencil class="w-4 h-4" />
                  </button>
                  <button
                    type="button"
                    class="p-1.5 rounded-lg text-slate-600 hover:bg-rose-50 hover:text-rose-600 cursor-pointer disabled:opacity-40"
                    :title="auth.isDemoAdmin ? 'Blocked for Demo Admin (click to test 403 guard)' : 'Delete'"
                    @click="deleteProduct(product)"
                  >
                    <Trash2 class="w-4 h-4" />
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <PaginationBar :page="page" :total-pages="totalPages" :total="total" @change="fetchProducts" />
    </div>

    <!-- Create / Edit Modal -->
    <div v-if="modalOpen" class="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50">
      <div class="bg-white rounded-2xl shadow-xl w-full max-w-lg max-h-[90vh] overflow-y-auto p-6">
        <div class="flex items-center justify-between mb-4">
          <h2 class="text-lg font-bold text-slate-900">
            {{ editingId ? 'Edit Product' : 'Create Product' }}
          </h2>
          <button type="button" class="text-slate-400 hover:text-slate-700 cursor-pointer" @click="modalOpen = false">
            <X class="w-5 h-5" />
          </button>
        </div>

        <div v-if="modalError" class="mb-4 rounded-lg bg-rose-50 border border-rose-200 px-3.5 py-2 text-sm text-rose-700">
          {{ modalError }}
        </div>

        <form class="space-y-4" @submit.prevent="saveProduct">
          <div>
            <label class="block text-xs font-medium text-slate-700 mb-1">Name *</label>
            <input
              v-model="form.name"
              type="text"
              required
              class="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
            />
          </div>

          <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-medium text-slate-700 mb-1">Slug (optional)</label>
              <input
                v-model="form.slug"
                type="text"
                placeholder="auto-generated-from-name"
                class="w-full px-3 py-2 text-sm font-mono border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
              />
            </div>
            <div>
              <label class="block text-xs font-medium text-slate-700 mb-1">Price (NTD) *</label>
              <input
                v-model.number="form.price"
                type="number"
                min="0"
                required
                class="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
              />
            </div>
          </div>

          <div>
            <label class="block text-xs font-medium text-slate-700 mb-1">Description</label>
            <textarea
              v-model="form.description"
              rows="3"
              class="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
            />
          </div>

          <div>
            <label class="block text-xs font-medium text-slate-700 mb-1">Primary Image URL</label>
            <input
              v-model="form.imageUrl"
              type="text"
              placeholder="https://example.com/product.jpg"
              class="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
            />
          </div>

          <div class="flex flex-wrap gap-5 pt-1 text-sm text-slate-700">
            <label class="inline-flex items-center gap-2 cursor-pointer">
              <input v-model="form.active" type="checkbox" class="rounded border-slate-300 text-indigo-600" />
              Active
            </label>
            <label class="inline-flex items-center gap-2 cursor-pointer">
              <input v-model="form.featured" type="checkbox" class="rounded border-slate-300 text-indigo-600" />
              Featured
            </label>
            <label class="inline-flex items-center gap-2 cursor-pointer">
              <input v-model="form.isDigital" type="checkbox" class="rounded border-slate-300 text-indigo-600" />
              Digital Product
            </label>
          </div>

          <div v-if="form.isDigital">
            <label class="block text-xs font-medium text-slate-700 mb-1">Digital File Path</label>
            <input
              v-model="form.digitalFilePath"
              type="text"
              placeholder="digital/ebook-v1.pdf"
              class="w-full px-3 py-2 text-sm font-mono border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-indigo-500"
            />
          </div>

          <div class="flex justify-end gap-2 pt-3 border-t border-slate-200">
            <button
              type="button"
              class="px-4 py-2 text-sm font-medium rounded-lg border border-slate-300 text-slate-700 hover:bg-slate-50 cursor-pointer"
              @click="modalOpen = false"
            >
              Cancel
            </button>
            <button
              type="submit"
              :disabled="saving"
              class="px-4 py-2 text-sm font-semibold rounded-lg bg-indigo-600 text-white hover:bg-indigo-700 disabled:opacity-50 cursor-pointer"
            >
              {{ saving ? 'Saving...' : 'Save Product' }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>
