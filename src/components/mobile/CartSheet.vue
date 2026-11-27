<script setup>
import { computed, ref } from 'vue'
import { formatCurrency } from '../../lib/format'
import {
  appliedPromo, cart, cartCount, customerName, lineTotal, menuTotal, orderNote, orderType,
  paymentMethod, persist, promoDiscount, setOrderNote, setQty, subtotal, table, total,
} from '../../lib/store'

const props = defineProps({
  orderCode: { type: String, default: '' },
  tableLabel: { type: String, default: '' },
  needsTable: { type: Boolean, default: false },
  discounts: { type: Array, default: () => [] },
  appliedPromo: { type: Object, default: null },
  menuTotal: { type: Number, default: 0 },
})
const emit = defineEmits(['close', 'pay', 'pick-table', 'edit', 'delete', 'coupon', 'code', 'select'])

const promoCode = ref('')
const activePromos = computed(() => props.discounts.filter((item) => item.active && (!item.min || props.menuTotal >= item.min)))
const promoValue = (item) => item.type === 'percent' ? `${item.value}%` : formatCurrency(item.value)
const scopeLabel = (item) => String(item.scope || '').toLowerCase() === 'semua menu' ? 'Semua menu' : `Khusus ${item.scope}`
const scopeReady = (item) => {
  const scope = String(item.scope || '').toLowerCase()
  if (scope === 'semua menu') return true
  return cart.value.some((line) => line.name.toLowerCase() === scope || String(line.category || '').toLowerCase() === scope)
}

const methods = [
  { id: 'cash', label: 'Tunai', icon: 'payments' },
  { id: 'qris', label: 'QRIS', icon: 'qr_code_scanner' },
  { id: 'transfer', label: 'Transfer', icon: 'account_balance' },
]

function changeType(type) {
  orderType.value = type
  if (type === 'take-away') table.value = ''
  persist()
}

const note = computed({
  get: () => orderNote.value,
  set: (value) => setOrderNote(value),
})
</script>

<template>
  <div class="dt-sheet md:hidden" @click.self="emit('close')">
    <section class="dt-sheet-panel" role="dialog" aria-modal="true" aria-label="Keranjang pesanan">
      <div class="dt-handle"></div>

      <header class="flex items-center gap-2 px-3 pb-2 pt-1">
        <div class="min-w-0 flex-1">
          <h2 class="text-[16px] font-bold tracking-tight text-ink">Keranjang</h2>
          <p class="text-[12px] text-muted">{{ props.orderCode }}, {{ props.tableLabel }}</p>
        </div>
        <button type="button" class="dt-icon-btn bg-leaf-soft" aria-label="Tutup keranjang" @click="emit('close')">
          <span class="material-symbols-outlined text-[20px]">close</span>
        </button>
      </header>

      <div class="min-h-0 flex-1 space-y-3 overflow-y-auto px-3 pb-3 scrollbar-none">
        <div class="grid grid-cols-2 gap-1 rounded-xl bg-paper p-1">
          <button
            v-for="type in [['dine-in', 'Dine in'], ['take-away', 'Take away']]"
            :key="type[0]"
            type="button"
            class="flex min-h-[44px] items-center justify-center rounded-lg text-[13px] font-semibold"
            :class="orderType === type[0] ? 'bg-sheet text-leaf shadow-sm' : 'text-muted'"
            @click="changeType(type[0])"
          >{{ type[1] }}</button>
        </div>

        <button v-if="orderType === 'dine-in'" type="button" class="dt-card flex min-h-[48px] w-full items-center gap-2 px-3 text-left" @click="emit('pick-table')">
          <span class="material-symbols-outlined text-[20px] text-leaf">table_restaurant</span>
          <span class="min-w-0 flex-1 truncate text-[13px] font-semibold text-ink">{{ table ? `Meja ${table}` : 'Pilih meja dulu' }}</span>
          <span class="text-[12px] font-semibold text-leaf">Tukar</span>
        </button>
        <label v-else class="dt-card flex flex-col gap-1 px-3 py-2">
          <span class="text-[11px] text-muted">Nama pelanggan (opsional)</span>
          <input v-model="customerName" type="text" placeholder="Contoh: Andi" class="h-11 w-full bg-transparent text-[14px] text-ink focus:outline-none" />
        </label>

        <p v-if="!cart.length" class="dt-card flex flex-col items-center gap-2 px-4 py-8 text-center">
          <span class="material-symbols-outlined text-[36px] text-leaf">shopping_bag</span>
          <span class="text-[14px] font-semibold text-ink">Keranjang masih kosong</span>
          <span class="text-[12px] text-muted">Pilih menu untuk mulai pesanan.</span>
        </p>

        <ul v-else class="dt-card divide-y divide-line px-3">
          <li v-for="line in cart" :key="line.key" class="py-2.5">
            <div class="flex items-start gap-2">
              <button type="button" class="min-w-0 flex-1 text-left" @click="emit('edit', line)">
                <span class="block truncate text-[14px] font-semibold text-ink">{{ line.name }}</span>
                <span v-if="line.summary || line.note" class="block truncate text-[11px] text-muted">{{ line.summary || line.note }}</span>
              </button>
              <span class="dt-num shrink-0 text-[15px] font-extrabold text-leaf">{{ formatCurrency(lineTotal(line)) }}</span>
            </div>
            <div class="mt-2 flex items-center justify-between gap-2">
              <div class="flex items-center gap-1">
                <button type="button" class="dt-icon-btn" :aria-label="`Ubah ${line.name}`" @click="emit('edit', line)">
                  <span class="material-symbols-outlined text-[19px]">edit_note</span>
                </button>
                <button type="button" class="dt-icon-btn text-chili" :aria-label="`Hapus ${line.name}`" @click="emit('delete', line)">
                  <span class="material-symbols-outlined text-[19px]">delete</span>
                </button>
              </div>
              <div class="flex items-center gap-1 rounded-xl bg-paper p-0.5">
                <button type="button" class="dt-icon-btn" aria-label="Kurangi jumlah" @click="setQty(line.key, line.qty - 1)">
                  <span class="material-symbols-outlined text-[19px]">remove</span>
                </button>
                <span class="dt-num w-7 text-center text-[14px] font-extrabold text-ink">{{ line.qty }}</span>
                <button type="button" class="dt-icon-btn text-leaf" aria-label="Tambah jumlah" @click="setQty(line.key, line.qty + 1)">
                  <span class="material-symbols-outlined text-[19px]">add</span>
                </button>
              </div>
            </div>
          </li>
        </ul>

        <div class="dt-card p-2.5">
          <div class="flex items-center justify-between gap-2">
            <p class="text-[12px] font-bold text-ink">Promo</p>
            <button type="button" class="min-h-[44px] px-1 text-[11px] font-semibold text-leaf" @click="emit('coupon')">Lihat semua</button>
          </div>
          <div class="flex gap-2">
            <input v-model="promoCode" type="text" placeholder="Ketik kode promo" class="h-12 min-w-0 flex-1 rounded-lg border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" aria-label="Kode promo" @keyup.enter="emit('code', promoCode)" />
            <button type="button" class="min-h-[48px] shrink-0 rounded-lg bg-leaf px-3 text-[12px] font-bold text-on-leaf" @click="emit('code', promoCode)">Pakai</button>
          </div>
          <p v-if="appliedPromo" class="mt-2 text-[11px] font-semibold text-leaf">{{ appliedPromo.code }} diterapkan</p>
          <div v-if="activePromos.length" class="mt-2 flex gap-1.5 overflow-x-auto pb-1 scrollbar-none">
            <button
              v-for="item in activePromos"
              :key="item.id"
              type="button"
              class="flex min-h-[44px] shrink-0 items-center gap-1.5 rounded-lg border px-2.5 text-[11px] font-semibold"
              :class="appliedPromo?.id === item.id ? 'border-leaf bg-leaf text-on-leaf' : 'border-line bg-paper text-ink'"
              @click="emit('select', item)"
            >
              <span class="material-symbols-outlined text-[16px]">confirmation_number</span>
              <span>
                <span class="block font-bold">{{ item.code }}, {{ promoValue(item) }}</span>
                <span class="block text-[10px] font-medium" :class="scopeReady(item) ? 'opacity-80' : 'text-chili'">{{ scopeLabel(item) }}{{ scopeReady(item) ? '' : ', belum ada item cocok' }}</span>
              </span>
            </button>
          </div>
        </div>

        <label class="dt-card flex flex-col gap-1 px-3 py-2">
          <span class="text-[11px] text-muted">Catatan pesanan (opsional)</span>
          <textarea :value="note" rows="2" placeholder="mis. bungkus terpisah" class="w-full resize-none bg-transparent text-[14px] text-ink placeholder:text-muted focus:outline-none" @input="note = $event.target.value"></textarea>
        </label>

        <div class="grid grid-cols-3 gap-1 rounded-xl bg-paper p-1">
          <button
            v-for="method in methods"
            :key="method.id"
            type="button"
            class="flex min-h-[44px] items-center justify-center gap-1 rounded-lg text-[12px] font-semibold"
            :class="paymentMethod === method.id ? 'bg-sheet text-leaf shadow-sm' : 'text-muted'"
            @click="paymentMethod = method.id"
          >
            <span class="material-symbols-outlined text-[18px]">{{ method.icon }}</span>{{ method.label }}
          </button>
        </div>
      </div>

      <footer class="dt-safe-bottom border-t border-line bg-sheet px-3 pt-2">
        <div class="flex items-center justify-between py-0.5 text-[12px] text-muted">
          <span>Subtotal</span><span class="dt-num">{{ formatCurrency(subtotal) }}</span>
        </div>
        <div v-if="subtotal > menuTotal" class="flex items-center justify-between py-0.5 text-[12px] text-saffron">
          <span>Diskon menu</span><span class="dt-num">− {{ formatCurrency(subtotal - menuTotal) }}</span>
        </div>
        <div v-if="promoDiscount" class="flex items-center justify-between py-0.5 text-[12px] text-leaf">
          <span>Diskon kupon</span><span class="dt-num">− {{ formatCurrency(promoDiscount) }}</span>
        </div>
        <div class="flex items-baseline justify-between pt-1">
          <span class="text-[13px] font-bold text-ink">Total</span>
          <strong class="dt-num text-[30px] font-extrabold leading-none text-leaf">{{ formatCurrency(total) }}</strong>
        </div>
        <p v-if="needsTable && cart.length" class="pt-1 text-[12px] font-semibold text-chili">Pilih meja dulu sebelum membayar.</p>
        <button type="button" class="dt-primary-btn mt-2 w-full" :disabled="!cart.length || needsTable" @click="emit('pay')">
          <span class="material-symbols-outlined text-[20px]">shopping_cart_checkout</span>
          Bayar {{ formatCurrency(total) }}
        </button>
      </footer>
    </section>
  </div>
</template>
