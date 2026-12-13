<script setup>
import { computed, ref } from 'vue'
import { formatCurrency } from '../../lib/format'
import { cart } from '../../lib/store'
import { isPromoActive } from '../../lib/pos-rules'

const props = defineProps({
  discounts: { type: Array, required: true },
  appliedPromo: { type: Object, default: null },
  menuTotal: { type: Number, default: 0 },
})
const emit = defineEmits(['close', 'select', 'code', 'remove'])

const code = ref('')
const active = computed(() => props.discounts.filter((item) => isPromoActive(item)))

const valueLabel = (item) => item.type === 'percent' ? `${item.value}%` : formatCurrency(item.value)
const eligible = (item) => !item.min || props.menuTotal >= item.min
const shortfall = (item) => Math.max(0, item.min - props.menuTotal)
const scopeLabel = (item) => String(item.scope || '').toLowerCase() === 'semua menu' ? 'Semua menu' : `Khusus ${item.scope}`
const scopeReady = (item) => {
  const scope = String(item.scope || '').toLowerCase()
  if (scope === 'semua menu') return true
  return cart.value.some((line) => line.name.toLowerCase() === scope || String(line.category || '').toLowerCase() === scope)
}
</script>

<template>
  <div class="dt-sheet z-[60] md:items-center md:p-4" @click.self="emit('close')">
    <section class="dt-sheet-panel md:max-w-md md:rounded-2xl" role="dialog" aria-modal="true" aria-label="Pilih kupon promo">
      <div class="dt-handle"></div>
      <header class="flex items-center gap-2 px-3 pb-2 pt-1">
        <div class="min-w-0 flex-1">
          <h2 class="text-[16px] font-bold tracking-tight text-ink">Pilih kupon</h2>
           <p class="text-[12px] text-muted">Bisa dipilih sebelum atau sesudah menu masuk keranjang.</p>
           <p class="mt-1 text-[11px] font-semibold text-secondary">Tidak dapat ditumpuk dengan promo menu; potongan terbesar yang dipakai.</p>
        </div>
        <button type="button" class="dt-icon-btn bg-leaf-soft" aria-label="Tutup kupon" @click="emit('close')">
          <span class="material-symbols-outlined text-[20px]">close</span>
        </button>
      </header>

      <div class="min-h-0 flex-1 space-y-3 overflow-y-auto px-3 pb-3 scrollbar-none">
        <form class="flex gap-2" @submit.prevent="emit('code', code)">
          <input v-model="code" type="text" placeholder="Masukkan kode promo" class="h-12 min-w-0 flex-1 rounded-xl border border-line bg-sheet px-3 text-[14px] text-ink focus:outline-none" aria-label="Kode promo" />
          <button type="submit" class="dt-primary-btn shrink-0 px-4">Pakai</button>
        </form>

        <p v-if="appliedPromo" class="dt-card flex items-center gap-2 px-3 py-2.5">
          <span class="material-symbols-outlined text-[20px] text-leaf">check_circle</span>
          <span class="min-w-0 flex-1 text-[13px] font-semibold text-ink">{{ appliedPromo.code }} sedang dipakai</span>
          <button type="button" class="min-h-[44px] px-2 text-[12px] font-bold text-chili" @click="emit('remove')">Lepas</button>
        </p>

        <p v-if="!active.length" class="dt-card px-4 py-8 text-center text-[13px] text-muted">Belum ada promo aktif.</p>

        <button
          v-for="item in active"
          :key="item.id"
          type="button"
          class="dt-coupon flex min-h-[72px] w-full items-center gap-3 bg-saffron-soft px-3 text-left disabled:cursor-not-allowed disabled:opacity-50"
          :class="appliedPromo?.id === item.id ? 'ring-2 ring-leaf' : ''"
          :disabled="!eligible(item)"
          :aria-pressed="appliedPromo?.id === item.id"
          @click="emit('select', item)"
        >
          <span class="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-sheet text-saffron">
            <span class="material-symbols-outlined text-[22px]">confirmation_number</span>
          </span>
          <span class="min-w-0 flex-1">
            <span class="block truncate text-[14px] font-bold text-ink">{{ item.name }}</span>
            <span class="block truncate text-[11px] text-muted">{{ item.code }}, {{ scopeLabel(item) }}</span>
            <span v-if="!eligible(item)" class="block text-[11px] font-semibold text-chili">Belanja {{ formatCurrency(shortfall(item)) }} lagi</span>
            <span v-else-if="!scopeReady(item)" class="block text-[11px] font-semibold text-chili">Tambah dulu {{ item.scope }}</span>
          </span>
          <span class="dt-num shrink-0 text-[18px] font-extrabold text-leaf">{{ valueLabel(item) }}</span>
        </button>
      </div>
    </section>
  </div>
</template>
