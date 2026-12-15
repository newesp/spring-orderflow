<script setup lang="ts">
defineProps<{
  page: number
  totalPages: number
  total: number
}>()

defineEmits<{
  (e: 'change', nextPage: number): void
}>()
</script>

<template>
  <div
    v-if="totalPages > 1"
    class="flex items-center justify-between px-4 py-3 bg-white border-t border-slate-200 text-sm"
  >
    <p class="text-slate-600">
      Page <span class="font-medium text-slate-900">{{ page }}</span> of
      <span class="font-medium text-slate-900">{{ totalPages }}</span>
      <span class="text-slate-400 ml-1">({{ total }} total)</span>
    </p>
    <div class="flex items-center gap-2">
      <button
        type="button"
        :disabled="page <= 1"
        class="px-3 py-1.5 rounded-lg border border-slate-300 text-slate-700 font-medium hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
        @click="$emit('change', page - 1)"
      >
        Previous
      </button>
      <button
        type="button"
        :disabled="page >= totalPages"
        class="px-3 py-1.5 rounded-lg border border-slate-300 text-slate-700 font-medium hover:bg-slate-50 disabled:opacity-40 disabled:cursor-not-allowed cursor-pointer"
        @click="$emit('change', page + 1)"
      >
        Next
      </button>
    </div>
  </div>
</template>
