<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { formatCurrency } from '../../lib/format'
import { basePrice } from '../../lib/store'

const props = defineProps({
  item: { type: Object, required: true },
  groups: { type: Array, default: () => [] },
  initial: { type: Object, default: null },
})
const emit = defineEmits(['close', 'add'])

const qty = ref(props.initial?.qty || 1)
const note = ref(props.initial?.note || '')
const chosen = reactive({})

const base = computed(() => basePrice(props.item))

props.groups.forEach((group) => {
  const saved = props.initial?.selections?.[group.id]
  if (group.type === 'multi') {
    chosen[group.id] = Array.isArray(saved) ? [...saved] : group.options.filter((o) => o.isDefault).map((o) => o.id)
  } else {
    chosen[group.id] = saved || group.options.find((o) => o.isDefault)?.id || (group.required ? group.options[0]?.id : null)
  }
})

const optionsOf = (group) => group.type === 'multi'
  ? group.options.filter((o) => chosen[group.id].includes(o.id))
  : [group.options.find((o) => o.id === chosen[group.id])].filter(Boolean)

const extra = computed(() => props.groups.reduce((sum, group) => (
  sum + optionsOf(group).reduce((s, o) => s + (Number(o.extraPrice) || 0), 0)
), 0))

const unit = computed(() => base.value + extra.value)
const valid = computed(() => props.groups.every((g) => (
  !g.required || (g.type === 'multi' ? chosen[g.id].length > 0 : Boolean(chosen[g.id]))
)))

function isChosen(group, option) {
  return group.type === 'multi' ? chosen[group.id].includes(option.id) : chosen[group.id] === option.id
}

function toggle(group, option) {
  if (group.type === 'multi') {
    const list = chosen[group.id]
    const i = list.indexOf(option.id)
    if (i === -1) list.push(option.id)
    else list.splice(i, 1)
  } else {
    chosen[group.id] = option.id
  }
}

function confirm() {
  if (!valid.value) return
  const summary = props.groups.flatMap((g) => optionsOf(g)).map((o) => ((Number(o.extraPrice) || 0) > 0 ? `+${o.name}` : o.name)).join(', ')
  const selKey = props.groups.map((g) => `${g.id}:${g.type === 'multi' ? [...chosen[g.id]].sort().join('.') : chosen[g.id]}`).join(';')
  emit('add', {
    qty: qty.value,
    note: note.value.trim(),
    extra: extra.value,
    summary,
    selKey,
    selections: JSON.parse(JSON.stringify(chosen)),
  })
}

function onKeydown(event) {
  if (event.key === 'Escape') emit('close')
}
onMounted(() => window.addEventListener('keydown', onKeydown))
onUnmounted(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div class="dt-sheet z-[60] sm:items-center sm:p-4" @click.self="$emit('close')">
    <section class="dt-sheet-panel sm:max-w-[640px] sm:rounded-2xl" role="dialog" aria-modal="true" aria-labelledby="variant-title">
      <div class="dt-handle sm:hidden"></div>
      <header class="flex items-start gap-3 border-b border-line px-3 pb-3 pt-1 sm:px-6 sm:pb-5 sm:pt-5">
        <img v-if="item.image" :src="item.image" :alt="item.name" class="h-14 w-14 shrink-0 rounded-xl object-cover" />
        <div class="min-w-0 flex-1">
          <p class="text-[11px] text-muted">{{ item.category }}</p>
          <h2 id="variant-title" class="truncate font-display text-[19px] font-extrabold tracking-tight text-ink sm:text-headline-md sm:text-primary">{{ item.name }}</h2>
          <p class="dt-num text-[13px] font-bold text-leaf">
            <span v-if="item.promoPercent" class="mr-1 text-muted line-through">{{ formatCurrency(item.price) }}</span>
            {{ formatCurrency(base) }}
          </p>
        </div>
        <button type="button" class="dt-icon-btn" aria-label="Tutup" @click="$emit('close')">
          <span class="material-symbols-outlined">close</span>
        </button>
      </header>

      <div class="min-h-0 flex-1 space-y-5 overflow-y-auto px-3 py-3 scrollbar-none sm:px-6 sm:py-5">
        <fieldset v-for="group in groups" :key="group.id">
          <legend class="mb-2 flex w-full items-center justify-between gap-2">
            <span class="flex flex-wrap items-center gap-2 text-[13px] font-semibold text-ink sm:text-label-md sm:text-primary">
              {{ group.name }}
              <span v-if="group.required" class="rounded-full bg-saffron-soft px-2 py-0.5 text-[11px] text-ink">Wajib</span>
            </span>
            <span v-if="group.type === 'multi'" class="text-[11px] text-muted">Bisa pilih lebih dari satu</span>
          </legend>
          <div class="grid" :class="group.options.length > 2 ? 'grid-cols-2 gap-2 sm:grid-cols-3' : 'grid-cols-2 gap-2'">
            <button
              v-for="option in group.options"
              :key="option.id"
              type="button"
              class="flex min-h-[48px] flex-col items-start gap-1 rounded-xl border-2 p-3 text-left"
              :class="isChosen(group, option) ? 'border-leaf bg-leaf-soft text-ink sm:border-white sm:bg-secondary-container sm:text-on-secondary-fixed' : 'border-line bg-sheet text-ink sm:border-surface-container-high sm:bg-transparent sm:text-on-surface'"
              :aria-pressed="isChosen(group, option)"
              @click="toggle(group, option)"
            >
              <span class="flex w-full items-center justify-between gap-1">
                <span class="text-[13px] font-semibold sm:text-label-md">{{ option.name }}</span>
                <span v-if="isChosen(group, option)" class="material-symbols-outlined text-[18px] text-leaf sm:text-secondary-container">{{ group.type === 'multi' ? 'check_box' : 'check_circle' }}</span>
                <span v-else-if="group.type === 'multi'" class="material-symbols-outlined text-[18px] text-muted sm:text-outline-variant">check_box_outline_blank</span>
              </span>
              <span v-if="option.extraPrice > 0" class="dt-num text-[12px] font-bold text-leaf sm:text-label-sm sm:text-secondary">+{{ formatCurrency(option.extraPrice) }}</span>
            </button>
          </div>
        </fieldset>

        <div>
          <label class="mb-1.5 block text-[13px] font-semibold text-ink sm:text-label-md sm:text-primary" for="variant-note">Catatan</label>
          <textarea id="variant-note" v-model="note" rows="3" placeholder="mis. jangan pakai bawang" class="w-full resize-none rounded-xl border border-line bg-paper p-3 text-[14px] text-ink placeholder:text-muted focus:outline-none sm:border-0 sm:bg-surface-container-low sm:text-body-md sm:placeholder:text-on-surface-variant"></textarea>
        </div>
      </div>

      <footer class="dt-safe-bottom flex flex-col items-stretch gap-3 border-t border-line px-3 pt-3 sm:flex-row sm:items-center sm:border-surface-container-high sm:px-6 sm:pb-4 sm:py-4">
        <div class="flex items-center gap-1 self-start rounded-xl bg-paper p-1 sm:bg-surface-container-low">
          <button type="button" class="dt-icon-btn" aria-label="Kurangi jumlah" @click="qty = Math.max(1, qty - 1)">−</button>
          <span class="dt-num w-8 text-center text-[14px] font-extrabold text-ink">{{ qty }}</span>
          <button type="button" class="dt-icon-btn text-leaf" aria-label="Tambah jumlah" @click="qty += 1">+</button>
        </div>
        <button type="button" class="dt-primary-btn flex-1 sm:rounded-xl sm:bg-secondary-container sm:text-label-md sm:text-on-secondary-fixed" :disabled="!valid" @click="confirm">
          <span class="material-symbols-outlined text-[20px]">shopping_bag</span>
          <span class="truncate">Tambah ke pesanan, {{ formatCurrency(unit * qty) }}</span>
        </button>
      </footer>
    </section>
  </div>
</template>
