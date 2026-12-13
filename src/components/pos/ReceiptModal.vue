<script setup>
import { onMounted, onUnmounted } from 'vue'
import { formatCurrency } from '../../lib/format'
import { store } from '../../mocks/data'
const props = defineProps({ receipt: { type: Object, required: true } })
const emit = defineEmits(['close'])
const onKey = (event) => { if (event.key === 'Escape') emit('close') }
onMounted(() => window.addEventListener('keydown', onKey))
onUnmounted(() => window.removeEventListener('keydown', onKey))

function print() {
  window.print()
}
</script>

<template>
  <div class="dt-sheet z-[60] md:items-center md:p-4" @click.self="emit('close')">
    <section class="dt-sheet-panel md:max-w-md md:rounded-2xl" role="dialog" aria-modal="true" aria-label="Struk transaksi">
      <div class="dt-handle print-hide md:hidden"></div>
      <header class="print-hide flex items-center justify-between border-b border-line px-3 pb-3 pt-1 md:border-surface-container-high md:px-6 md:pb-5 md:pt-5">
        <div>
          <h2 class="text-[16px] font-bold text-ink">Struk pembelian</h2>
          <p class="text-[12px] text-muted">{{ receipt.code }}, {{ receipt.orderLabel }}</p>
        </div>
        <button type="button" class="dt-icon-btn" aria-label="Tutup struk" @click="emit('close')"><span class="material-symbols-outlined">close</span></button>
      </header>

      <div class="min-h-0 flex-1 overflow-y-auto p-3 scrollbar-none md:p-5">
        <article class="receipt mx-auto w-full max-w-[300px] bg-white px-5 py-5 font-mono text-[11px] leading-relaxed text-black shadow-lg" style="clip-path: polygon(0 0.5rem, 100% 0, 100% 100%, 0 100%)">
          <p class="text-center text-[13px] font-bold">*** {{ store.name }} {{ store.badge }} ***</p>
          <p class="text-center">{{ store.address }}</p>
          <p class="text-center">Telp: {{ store.phone }}</p>
          <p class="my-1.5 border-t border-dashed border-black"></p>
          <div class="flex justify-between gap-2"><span class="min-w-0 break-all">No: {{ receipt.code }}</span><span class="shrink-0">{{ receipt.time }}</span></div>
          <div class="flex justify-between"><span>Kasir: {{ receipt.cashier }}</span><span>{{ receipt.date }}</span></div>
          <div class="flex justify-between"><span>Pesanan</span><span>{{ receipt.orderLabel }}</span></div>
          <p v-if="receipt.status">Status: {{ receipt.status }}</p>
          <p v-if="receipt.summaryOnly" class="my-2">Ringkasan transaksi. Rincian item, diskon, dan uang diterima tidak tersimpan pada data lama.</p>
          <p class="my-1.5 border-t border-dashed border-black"></p>
          <div v-for="(line, i) in receipt.items" :key="i" class="mb-1">
             <div class="flex justify-between"><span>{{ line.qty }}x {{ line.name }}</span><span>{{ formatCurrency(line.originalTotal ?? line.total) }}</span></div>
             <p v-if="line.itemDiscount" class="text-[10px]">Harga promo: {{ formatCurrency(line.total) }} (hemat {{ formatCurrency(line.itemDiscount) }})</p>
             <p v-if="line.summary" class="text-[10px]">({{ line.summary }})</p>
            <p v-if="line.note" class="italic text-[10px]">* {{ line.note }}</p>
          </div>
          <p class="my-1.5 border-t border-dashed border-black"></p>
          <template v-if="!receipt.summaryOnly">
            <div class="flex justify-between"><span>Subtotal</span><span>{{ formatCurrency(receipt.subtotal) }}</span></div>
            <template v-if="receipt.menuDiscount != null">
              <div class="flex justify-between"><span>Diskon menu</span><span>{{ formatCurrency(receipt.menuDiscount) }}</span></div>
              <div class="flex justify-between"><span>Promo {{ receipt.promoCode }}</span><span>{{ formatCurrency(receipt.promoDiscount) }}</span></div>
              <p class="text-[10px]">Potongan terbesar per item; promo tidak ditumpuk.</p>
            </template>
            <div v-else class="flex justify-between"><span>Diskon</span><span>{{ formatCurrency(receipt.discount) }}</span></div>
          </template>
          <p class="my-1.5 border-t border-dashed border-black"></p>
          <div class="flex justify-between text-[13px] font-bold"><span>TOTAL</span><span>{{ formatCurrency(receipt.total) }}</span></div>
          <p class="my-1.5 border-t border-dashed border-black"></p>
          <div v-if="!receipt.summaryOnly" class="flex justify-between"><span>Bayar ({{ receipt.methodLabel }})</span><span>{{ formatCurrency(receipt.cash || receipt.total) }}</span></div>
          <div v-if="receipt.cash" class="flex justify-between"><span>Kembali</span><span>{{ formatCurrency(receipt.change) }}</span></div>
          <template v-if="receipt.orderNote">
            <p class="my-1.5 border-t border-dashed border-black"></p>
            <p>Catatan: {{ receipt.orderNote }}</p>
          </template>
          <p class="my-1.5 border-t border-dashed border-black"></p>
          <p class="text-center">{{ store.footerNote }}</p>
          <p class="text-center">-- WARTIN POS v1.0 --</p>
        </article>
      </div>

      <footer class="print-hide dt-safe-bottom flex gap-2 border-t border-line px-3 pt-3 md:border-surface-container-high md:px-6 md:pb-4">
        <button type="button" class="min-h-[48px] flex-1 rounded-xl border border-line px-4 text-[13px] font-semibold text-ink" @click="emit('close')">Tutup</button>
        <button type="button" class="dt-primary-btn flex-1 md:rounded-xl" @click="print">
          <span class="material-symbols-outlined text-[20px]">print</span>Cetak struk
        </button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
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
