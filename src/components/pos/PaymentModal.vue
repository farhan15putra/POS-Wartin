<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { formatCurrency } from '../../lib/format'
import { cart } from '../../lib/store'
import { isPromoActive } from '../../lib/pos-rules'
import qrImage from '../../assets/websiteQRCode_noFrame.png'

const props = defineProps({
  method: { type: String, required: true },
  total: { type: Number, required: true },
  orderCode: { type: String, default: '' },
  table: { type: String, default: '' },
  cashier: { type: String, default: '' },
  itemCount: { type: Number, default: 0 },
  cashReceived: { type: [String, Number], default: '' },
  change: { type: Number, default: 0 },
  discounts: { type: Array, default: () => [] },
  appliedPromo: { type: Object, default: null },
  menuTotal: { type: Number, default: 0 },
  menuDiscount: { type: Number, default: 0 },
  promoDiscount: { type: Number, default: 0 },
  busy: { type: Boolean, default: false },
})
const emit = defineEmits(['close', 'finish', 'update:cash', 'apply-code', 'select-promo', 'remove-promo', 'coupon'])

const promoCode = ref('')
const activePromos = computed(() => props.discounts.filter((item) => isPromoActive(item) && (!item.min || props.menuTotal >= item.min)))
const promoValue = (item) => item.type === 'percent' ? `${item.value}%` : formatCurrency(item.value)
const scopeReady = (item) => {
  const scope = String(item.scope || '').toLowerCase()
  if (scope === 'semua menu') return true
  return cart.value.some((line) => line.name.toLowerCase() === scope || String(line.category || '').toLowerCase() === scope)
}

const titles = { cash: 'Pembayaran Tunai', qris: 'Pembayaran QRIS', transfer: 'Pembayaran Transfer' }
const icons = { cash: 'payments', qris: 'qr_code_scanner', transfer: 'account_balance' }

const received = computed(() => Number(props.cashReceived || 0))
const enough = computed(() => received.value >= props.total)
const shortfall = computed(() => Math.max(0, props.total - received.value))
const quick = computed(() => (
  [...new Set([props.total, 20000, 50000, 100000])].filter((v) => v >= props.total)
))

function onKeydown(event) {
  if (event.key === 'Escape') emit('close')
}
onMounted(() => window.addEventListener('keydown', onKeydown))
onUnmounted(() => window.removeEventListener('keydown', onKeydown))
</script>

<template>
  <div class="dt-sheet z-[60] sm:items-center sm:p-4" @click.self="$emit('close')">
    <section class="dt-sheet-panel sm:max-w-[480px] sm:rounded-2xl" role="dialog" aria-modal="true" aria-labelledby="pay-title">
      <div class="dt-handle sm:hidden"></div>
      <header class="flex items-start gap-3 border-b border-line px-3 pb-3 pt-1 sm:border-surface-container-high sm:px-5 sm:pb-5 sm:pt-5">
        <span class="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-leaf text-on-leaf">
          <span class="material-symbols-outlined text-[22px]">{{ icons[method] }}</span>
        </span>
        <div class="min-w-0 flex-1">
          <h2 id="pay-title" class="text-[16px] font-bold tracking-tight text-ink sm:text-headline-sm sm:text-primary">{{ titles[method] }}</h2>
          <p class="truncate text-[12px] text-muted sm:text-label-sm sm:text-on-surface-variant">{{ orderCode }}, {{ table }}</p>
        </div>
        <button type="button" class="dt-icon-btn" aria-label="Tutup" @click="$emit('close')">
          <span class="material-symbols-outlined">close</span>
        </button>
      </header>

      <div class="flex min-h-0 flex-1 flex-col gap-5 overflow-y-auto px-3 py-4 scrollbar-none sm:px-5 sm:py-5">
        <!-- The number leads -->
        <div class="rounded-2xl bg-leaf-soft px-5 py-4 text-center">
          <p class="text-[12px] text-muted sm:text-label-sm sm:text-on-surface-variant">Total tagihan untuk {{ itemCount }} item</p>
          <p class="dt-num mt-1 text-[34px] font-extrabold leading-none text-leaf sm:text-headline-xl sm:text-primary">{{ formatCurrency(total) }}</p>
        </div>

        <!-- PROMO -->
        <div class="rounded-xl border border-line p-3">
          <div class="flex items-center justify-between gap-2">
            <p class="text-[12px] font-bold text-ink">Kode promo</p>
            <button type="button" class="min-h-[44px] px-1 text-[11px] font-semibold text-leaf" @click="emit('coupon')">Lihat promo aktif</button>
          </div>
          <div class="mt-1 flex gap-2">
            <input v-model="promoCode" type="text" placeholder="Masukkan kode promo" class="h-12 min-w-0 flex-1 rounded-lg border border-line bg-paper px-3 text-[14px] text-ink focus:border-leaf focus:outline-none" aria-label="Kode promo pembayaran" @keyup.enter="emit('apply-code', promoCode)" />
            <button type="button" class="min-h-[48px] shrink-0 rounded-lg bg-leaf px-3 text-[12px] font-bold text-on-leaf" @click="emit('apply-code', promoCode)">Pakai</button>
          </div>
           <p v-if="appliedPromo" class="mt-2 text-[11px] font-semibold text-leaf">
             {{ appliedPromo.code }} diterapkan
             <button type="button" class="ml-1 font-bold text-chili" @click="emit('remove-promo')">Lepas</button>
           </p>
           <div v-if="appliedPromo && (menuDiscount || promoDiscount)" class="mt-3 space-y-1 border-t border-line pt-2 text-[11px]">
             <div class="flex justify-between text-muted"><span>Diskon menu</span><span>− {{ formatCurrency(menuDiscount) }}</span></div>
             <div class="flex justify-between text-tertiary"><span>Kupon {{ appliedPromo.code }}</span><span>− {{ formatCurrency(promoDiscount) }}</span></div>
             <p class="text-muted">Potongan terbesar per item dipakai; diskon tidak ditumpuk.</p>
           </div>
          <div v-if="activePromos.length" class="mt-2 flex gap-1.5 overflow-x-auto pb-1 scrollbar-none">
            <button
              v-for="item in activePromos"
              :key="item.id"
              type="button"
              class="flex min-h-[44px] shrink-0 items-center gap-1 rounded-lg border px-2.5 text-[11px] font-semibold"
              :class="appliedPromo?.id === item.id ? 'border-leaf bg-leaf text-on-leaf' : 'border-line bg-paper text-ink'"
              @click="emit('select-promo', item)"
            >
              <span class="material-symbols-outlined text-[16px]">confirmation_number</span>
              {{ item.code }}, {{ promoValue(item) }}<span v-if="!scopeReady(item)" class="text-chili">, khusus {{ item.scope }}</span>
            </button>
          </div>
        </div>

        <!-- CASH -->
        <template v-if="method === 'cash'">
          <div class="flex flex-col gap-2">
            <div class="flex items-center justify-between gap-2">
              <label class="text-[13px] font-semibold text-ink sm:text-label-md sm:text-on-surface" for="cash-input">Uang diterima</label>
              <span v-if="received > 0 && !enough" class="dt-num text-[12px] font-bold text-chili sm:text-label-sm sm:text-error">Kurang {{ formatCurrency(shortfall) }}</span>
              <span v-else-if="received > 0" class="dt-num text-[12px] font-bold text-leaf sm:text-label-sm sm:text-tertiary">Kembalian {{ formatCurrency(change) }}</span>
            </div>
            <div class="flex items-center gap-2 rounded-xl border-2 bg-sheet px-4" :class="received > 0 && !enough ? 'border-chili' : 'border-line focus-within:border-leaf'">
              <span class="dt-num text-[18px] font-extrabold text-muted">Rp</span>
              <input
                id="cash-input"
                type="text"
                inputmode="numeric"
                pattern="[0-9]*"
                placeholder="0"
                class="dt-num h-14 w-full bg-transparent text-right text-[26px] font-extrabold text-ink focus:outline-none sm:h-12 sm:text-headline-lg sm:text-primary"
                :value="cashReceived"
                @input="$emit('update:cash', $event.target.value)"
              />
            </div>
          </div>

          <div class="flex flex-col gap-2">
            <p class="text-[12px] font-semibold text-muted">Nominal cepat</p>
            <div class="grid grid-cols-3 gap-2">
              <button
                v-for="amount in quick"
                :key="amount"
                type="button"
                class="flex min-h-[52px] flex-col items-center justify-center rounded-xl border px-1 py-1.5 text-[12px] font-semibold leading-tight"
                :class="received === amount ? 'border-leaf bg-leaf text-on-leaf' : 'border-line bg-sheet text-ink'"
                @click="$emit('update:cash', amount)"
              >
                <span class="text-[10px] opacity-80">{{ amount === total ? 'Uang pas' : 'Nominal' }}</span>
                <span class="dt-num">{{ formatCurrency(amount) }}</span>
              </button>
            </div>
          </div>
        </template>

        <!-- QRIS -->
        <template v-else-if="method === 'qris'">
          <div class="flex flex-col items-center gap-3">
            <img :src="qrImage" alt="QRIS dummy, bukan kode pembayaran asli" class="h-52 w-52 rounded-xl bg-white p-3 object-contain ring-1 ring-line" />
            <p class="text-center text-[13px] text-muted">Pindai dengan aplikasi bank atau e-wallet</p>
            <div class="flex w-full items-center justify-between rounded-xl bg-paper px-4 py-3 text-[12px]">
              <span class="text-muted">Status</span>
              <span class="flex items-center gap-1.5 font-semibold text-leaf">
                <span class="h-2 w-2 rounded-full bg-leaf"></span>Menunggu pembayaran
              </span>
            </div>
          </div>
        </template>

        <!-- TRANSFER -->
        <template v-else>
          <div class="rounded-xl border border-line bg-paper p-4">
            <p class="text-[12px] text-muted">Transfer ke rekening</p>
            <p class="mt-1 font-display text-[18px] font-extrabold text-ink">[BANK TUJUAN TOKO]</p>
            <p class="dt-num text-[22px] font-extrabold text-leaf">[NOMOR REKENING]</p>
            <p class="mt-1 text-[13px] text-muted">a.n. [NAMA PEMILIK REKENING]</p>
          </div>
          <p class="text-[13px] text-muted">Pastikan nominal transfer sesuai total tagihan sebelum konfirmasi.</p>
        </template>
      </div>

      <footer class="dt-safe-bottom grid grid-cols-1 gap-2 border-t border-line px-3 pt-3 sm:grid-cols-[auto_1fr] sm:border-surface-container-high sm:px-5 sm:pb-4 sm:py-4">
        <button type="button" class="min-h-[48px] rounded-xl border border-line px-5 text-[13px] font-semibold text-ink sm:border-surface-container-high sm:text-label-md sm:text-primary" @click="$emit('close')">Batal</button>
        <button
          type="button"
          class="dt-primary-btn w-full sm:rounded-xl sm:bg-secondary-container sm:text-label-md sm:text-on-secondary-fixed"
          :disabled="busy || (method === 'cash' && !enough)"
          @click="$emit('finish')"
        >
          <span class="material-symbols-outlined text-[20px]">{{ method === 'cash' ? 'check_circle' : method === 'transfer' ? 'account_balance' : 'verified' }}</span>
          {{ busy ? 'Menyimpan pembayaran...' : 'Konfirmasi Pembayaran' }}
        </button>
      </footer>
    </section>
  </div>
</template>
