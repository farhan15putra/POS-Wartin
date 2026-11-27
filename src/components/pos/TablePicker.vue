<script setup>
import { onMounted, ref } from 'vue'

const props = defineProps({
  selected: { type: String, default: '' },
  tables: { type: Array, required: true },
})
const emit = defineEmits(['select', 'close', 'takeaway'])

const picked = ref(props.selected || '')
const panel = ref(null)

onMounted(() => panel.value?.focus())

function pick(id) {
  picked.value = id
}

function onKeydown(event) {
  if (event.key === 'Escape') emit('close')
}
</script>

<template>
  <div class="dt-sheet z-[60] sm:items-center sm:p-4" @click.self="$emit('close')">
    <section
      ref="panel"
      tabindex="-1"
      class="dt-sheet-panel px-3 pb-3 pt-0 focus:outline-none sm:max-w-lg sm:rounded-2xl sm:px-6 sm:pb-6 sm:pt-5"
      role="dialog"
      aria-modal="true"
      aria-labelledby="table-title"
      @keydown="onKeydown"
    >
      <div class="dt-handle sm:hidden"></div>
      <header class="mb-3 flex items-start justify-between gap-2 pt-1 sm:mb-5 sm:pt-0">
        <div class="min-w-0">
          <h2 id="table-title" class="font-display text-[20px] font-extrabold tracking-tight text-ink sm:text-headline-md sm:text-primary">Pilih meja</h2>
          <p class="text-[12px] text-muted sm:text-label-sm sm:text-on-surface-variant">Tentukan meja pelanggan sebelum pesanan dibuat.</p>
        </div>
        <button type="button" class="dt-icon-btn" aria-label="Tutup" @click="$emit('close')">
          <span class="material-symbols-outlined">close</span>
        </button>
      </header>

      <div class="min-h-0 flex-1 overflow-y-auto rounded-2xl border border-dashed border-line bg-paper p-3 scrollbar-none sm:p-4">
        <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
          <p class="text-[12px] font-semibold text-ink">Area makan</p>
          <div class="flex items-center gap-3 text-[11px] text-muted">
            <span class="flex items-center gap-1.5"><span class="h-2.5 w-2.5 rounded-full bg-leaf"></span>Kosong</span>
            <span class="flex items-center gap-1.5"><span class="h-2.5 w-2.5 rounded-full bg-saffron"></span>Terisi</span>
          </div>
        </div>
        <div class="grid grid-cols-2 gap-2 sm:grid-cols-4">
          <button
            v-for="t in tables"
            :key="t.id"
            type="button"
            class="flex min-h-[68px] flex-col items-center justify-center gap-0.5 rounded-2xl border-2 py-2"
            :class="picked === t.id ? 'border-leaf bg-leaf text-on-leaf' : 'border-line bg-sheet text-ink'"
            :aria-pressed="picked === t.id"
            @click="pick(t.id)"
          >
            <span class="text-[10px] font-semibold opacity-80">Meja</span>
            <span class="dt-num text-[22px] font-extrabold leading-none">{{ t.id }}</span>
            <span class="text-[10px] font-semibold" :class="t.status === 'terisi' ? (picked === t.id ? '' : 'text-saffron') : (picked === t.id ? '' : 'text-leaf')">{{ t.status === 'terisi' ? 'Terisi' : 'Kosong' }}</span>
          </button>
        </div>
      </div>

      <div class="dt-safe-bottom mt-3 flex flex-col gap-2 pt-2 sm:mt-5 sm:flex-row sm:items-center sm:justify-between sm:pb-0 sm:pt-0">
        <button type="button" class="flex min-h-[48px] items-center justify-center gap-1.5 rounded-xl border border-line px-4 text-[13px] font-semibold text-ink" @click="$emit('takeaway')">
          <span class="material-symbols-outlined text-[18px]">takeout_dining</span>Take away
        </button>
        <button
          type="button"
          class="dt-primary-btn w-full sm:w-auto"
          :disabled="!picked"
          @click="$emit('select', picked)"
        >
          <span class="material-symbols-outlined text-[20px]">check</span>{{ picked ? `Gunakan Meja ${picked}` : 'Pilih meja dulu' }}
        </button>
      </div>
    </section>
  </div>
</template>