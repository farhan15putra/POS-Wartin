<script setup>
import { ref } from 'vue'
import { formatCurrency } from '../../lib/format'
import { store } from '../../mocks/data'
const props = defineProps({ receipt: { type: Object, required: true } })
const emit = defineEmits(['new'])
const kitchenOpen = ref(typeof window !== 'undefined' && window.innerWidth >= 1024)

function printReceipt() {
  window.print()
}
</script>

<template>
  <div class="dt-sheet z-[60] sm:items-center sm:p-4">
    <section class="dt-sheet-panel sm:max-w-5xl sm:rounded-2xl" role="dialog" aria-modal="true" aria-labelledby="success-title">
      <div class="dt-handle print-hide sm:hidden"></div>

      <div class="min-h-0 flex-1 overflow-y-auto px-3 pb-3 scrollbar-none sm:p-4">
        <div class="grid grid-cols-1 gap-3 lg:grid-cols-3">
          <!-- Ringkasan -->
          <section class="dt-card p-3 print-hide sm:p-6">
            <header class="flex items-center gap-3">
              <span class="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-leaf text-on-leaf">
                <span class="material-symbols-outlined text-[24px]">check</span>
              </span>
              <div class="min-w-0">
                <h2 id="success-title" class="text-[16px] font-bold tracking-tight text-ink">Pembayaran berhasil</h2>
                <p class="truncate text-[12px] text-muted">{{ receipt.code }}, {{ receipt.orderLabel }}</p>
              </div>
            </header>
            <p class="mt-2 text-[12px] text-muted">{{ receipt.date }}, {{ receipt.time }}, kasir {{ receipt.cashier }}</p>

            <div class="mt-4 rounded-2xl bg-leaf-soft px-5 py-4 text-center">
              <p class="text-[12px] text-muted">Total dibayar</p>
              <p class="dt-num mt-1 text-[34px] font-extrabold leading-none text-leaf">{{ formatCurrency(receipt.total) }}</p>
            </div>

            <dl class="mt-2 divide-y divide-line text-[13px]">
              <div class="flex items-center justify-between py-2.5">
                <dt class="text-muted">Metode</dt>
                <dd class="font-semibold text-ink">{{ receipt.methodLabel }}</dd>
              </div>
              <div v-if="receipt.method === 'cash'" class="flex items-center justify-between py-2.5">
                <dt class="text-muted">Uang diterima</dt>
                <dd class="dt-num font-semibold text-ink">{{ formatCurrency(receipt.cash) }}</dd>
              </div>
              <div v-if="receipt.method === 'cash'" class="flex items-center justify-between py-2.5">
                <dt class="text-muted">Kembalian</dt>
                <dd class="dt-num text-[20px] font-extrabold text-leaf">{{ formatCurrency(receipt.change) }}</dd>
              </div>
            </dl>
          </section>

          <!-- Struk 58mm -->
          <section class="receipt mx-auto w-full max-w-[300px] self-start bg-white px-5 py-5 font-mono text-[11px] leading-relaxed text-black shadow-lg" aria-label="Struk transaksi">
            <p class="text-center text-[13px] font-bold">*** {{ store.name }} F&amp;B ***</p>
            <p class="text-center">{{ store.address }}</p>
            <p class="text-center">Telp: {{ store.phone }}</p>
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <div class="flex justify-between gap-2"><span class="min-w-0 break-all">No: {{ receipt.code }}</span><span class="shrink-0">{{ receipt.time }}</span></div>
            <div class="flex justify-between"><span>Kasir: {{ receipt.cashier }}</span><span>{{ receipt.date }}</span></div>
            <div class="flex justify-between"><span>Pesanan</span><span>{{ receipt.orderLabel }}</span></div>
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <div v-for="(line, i) in receipt.items" :key="i" class="mb-1">
              <div class="flex justify-between"><span>{{ line.qty }}x {{ line.name }}</span><span>{{ formatCurrency(line.total) }}</span></div>
              <p v-if="line.summary" class="text-[10px]">({{ line.summary }})</p>
              <p v-if="line.note" class="italic text-[10px]">* {{ line.note }}</p>
            </div>
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <div class="flex justify-between"><span>Subtotal</span><span>{{ formatCurrency(receipt.subtotal) }}</span></div>
            <div class="flex justify-between"><span>Diskon menu</span><span>{{ formatCurrency(receipt.menuDiscount ?? receipt.discount) }}</span></div>
            <div v-if="receipt.promoDiscount != null" class="flex justify-between"><span>Promo {{ receipt.promoCode }}</span><span>{{ formatCurrency(receipt.promoDiscount) }}</span></div>
            <p v-if="receipt.promoDiscount != null" class="text-[10px]">Potongan terbesar per item; promo tidak ditumpuk.</p>
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <div class="flex justify-between text-[13px] font-bold"><span>TOTAL</span><span>{{ formatCurrency(receipt.total) }}</span></div>
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <div class="flex justify-between"><span>Bayar ({{ receipt.methodLabel }})</span><span>{{ formatCurrency(receipt.cash || receipt.total) }}</span></div>
            <div v-if="receipt.method === 'cash'" class="flex justify-between"><span>Kembali</span><span>{{ formatCurrency(receipt.change) }}</span></div>
            <template v-if="receipt.orderNote">
              <p class="my-1.5 border-t border-dashed border-black"></p>
              <p>Catatan: {{ receipt.orderNote }}</p>
            </template>
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <p class="text-center">{{ store.footerNote }}</p>
            <p class="text-center">-- WARTIN POS v1.0 --</p>
          </section>

          <!-- Tiket dapur -->
          <details :open="kitchenOpen" class="dt-card self-start print-hide sm:p-5">
            <summary class="flex min-h-[48px] cursor-pointer items-center gap-2 px-3 py-2 lg:hidden">
              <span class="material-symbols-outlined text-[20px] text-leaf">soup_kitchen</span>
              <span class="flex-1 text-[13px] font-bold text-ink">Tiket dapur</span>
              <span class="material-symbols-outlined text-[20px] text-muted">expand_more</span>
            </summary>
            <div class="px-3 pb-3 lg:px-0 lg:pb-0">
              <div class="hidden items-center gap-2 border-b border-dashed border-line pb-3 lg:flex">
                <span class="material-symbols-outlined text-leaf">soup_kitchen</span>
                <div>
                  <h3 class="text-headline-sm text-primary">Tiket dapur</h3>
                  <p class="text-label-sm text-on-surface-variant">{{ receipt.code }}, {{ receipt.orderLabel }}, {{ receipt.time }}</p>
                </div>
              </div>
              <ul class="mt-3 flex flex-col gap-3">
                <li v-for="(line, i) in receipt.items" :key="i" class="border-b border-line pb-2.5 last:border-0">
                  <div class="flex items-baseline gap-2">
                    <span class="dt-num text-[20px] font-extrabold text-leaf">{{ line.qty }}×</span>
                    <span class="text-[13px] font-semibold text-ink">{{ line.name }}</span>
                  </div>
                  <p v-if="line.summary" class="mt-0.5 pl-7 text-[12px] text-muted">{{ line.summary }}</p>
                  <p v-if="line.note" class="mt-0.5 pl-7 text-[12px] italic text-chili">Catatan: {{ line.note }}</p>
                </li>
              </ul>
              <div v-if="receipt.orderNote" class="mt-3 rounded-xl bg-saffron-soft p-3">
                <p class="text-[11px] font-bold text-ink">Catatan pesanan</p>
                <p class="text-[13px] text-ink">{{ receipt.orderNote }}</p>
              </div>
            </div>
          </details>
        </div>
      </div>

      <footer class="dt-safe-bottom grid grid-cols-2 gap-2 border-t border-line px-3 pt-3 print-hide sm:grid-cols-2 sm:px-5 sm:pb-4">
        <button type="button" class="flex min-h-[48px] items-center justify-center gap-2 rounded-xl border border-line px-4 text-[13px] font-semibold text-ink" @click="printReceipt">
          <span class="material-symbols-outlined text-[20px]">print</span>Cetak struk
        </button>
        <button type="button" class="dt-primary-btn sm:rounded-xl" @click="emit('new')">
          <span class="material-symbols-outlined text-[20px]">add</span>Pesanan baru
        </button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.receipt {
  clip-path: polygon(0 0.5rem, 100% 0, 100% 100%, 0 100%);
}

@media print {
  @page {
    size: 58mm auto;
    margin: 0;
  }

  :global(body) {
    margin: 0 !important;
  }

  :global(body) * {
    visibility: hidden !important;
  }

  .receipt,
  .receipt * {
    visibility: visible !important;
  }

  .receipt {
    position: absolute !important;
    top: 0;
    left: 0;
    width: 58mm !important;
    max-width: 58mm !important;
    margin: 0 !important;
    box-shadow: none !important;
  }
}
</style>
