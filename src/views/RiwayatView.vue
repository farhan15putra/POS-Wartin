<script setup>
import { computed, ref } from 'vue'
import { transactions } from '../mocks/data'
import { formatCurrency } from '../lib/format'
import { showToast } from '../lib/store'
import { loadReceipt, syncStatus } from '../lib/sync'
import { dateKey } from '../lib/pos-rules'
import ReceiptModal from '../components/pos/ReceiptModal.vue'

const rows = computed(() => transactions)
const search = ref('')
const statusFilter = ref('semua')
const detail = ref(null)
const receipt = ref(null)
const voidReason = ref('')
const period = ref('today')
const startDate = ref(dateKey())
const endDate = ref(dateKey())
const loadingReceipt = ref(false)

async function openReceipt(id) {
  if (loadingReceipt.value) return
  loadingReceipt.value = true
  try {
    receipt.value = await loadReceipt(id)
  } catch (error) { showToast(error.message) }
  finally { loadingReceipt.value = false }
}

const statusMeta = {
  'Lunas': { label: 'Lunas', text: 'text-secondary' },
  'Belum Lunas': { label: 'Belum lunas', text: 'text-primary' },
  'Dibatalkan': { label: 'Dibatalkan', text: 'text-error' },
}
const statusKey = (s) => (s === 'Lunas' ? 'lunas' : s === 'Belum Lunas' ? 'belum' : 'batal')
const meta = (s) => statusMeta[s] || statusMeta['Belum Lunas']
const statusDesc = {
  'Lunas': 'Pembayaran sudah diterima.',
  'Belum Lunas': 'Menunggu pembayaran pelanggan.',
  'Dibatalkan': 'Transaksi dibatalkan dan tidak dihitung.',
}
const statusIcon = (s) => (s === 'Lunas' ? 'check_circle' : s === 'Belum Lunas' ? 'schedule' : 'cancel')
const stepIcons = ['Dibuat', 'Dibayar', 'Selesai']
const reached = (s) => (s === 'Lunas' ? 3 : s === 'Belum Lunas' ? 2 : 1)
const filters = [
  { id: 'semua', label: 'Semua' },
  { id: 'lunas', label: 'Lunas' },
  { id: 'belum', label: 'Belum lunas' },
  { id: 'batal', label: 'Dibatalkan' },
]

const periodRows = computed(() => {
  const today = dateKey()
  const week = dateKey(new Date(Date.now() - 6 * 86400000))
  return rows.value.filter((t) => {
    const date = dateKey(t.date)
    if (period.value === 'all') return true
    if (period.value === 'custom') return date && (!startDate.value || date >= startDate.value) && (!endDate.value || date <= endDate.value)
    return date >= (period.value === 'week' ? week : today) && date <= today
  })
})
const filtered = computed(() => periodRows.value.filter((t) => {
  const okStatus = statusFilter.value === 'semua' || statusKey(t.status) === statusFilter.value
  return okStatus && t.id.toLowerCase().includes(search.value.toLowerCase())
}))
const summary = computed(() => {
  const lunas = periodRows.value.filter((t) => t.status === 'Lunas')
  return {
    lunas: lunas.length,
    revenue: lunas.reduce((s, t) => s + t.total, 0),
    unpaid: periodRows.value.filter((t) => t.status === 'Belum Lunas').length,
    canceled: periodRows.value.filter((t) => t.status === 'Dibatalkan').length,
  }
})

function doVoid() {
  detail.value.status = 'Dibatalkan'
  syncStatus(detail.value.id, 'Dibatalkan')
  showToast(`${detail.value.id} dibatalkan${voidReason.value ? `: ${voidReason.value}` : ''}`)
  detail.value = null
  voidReason.value = ''
}

function markPaid() {
  detail.value.status = 'Lunas'
  syncStatus(detail.value.id, 'Lunas')
  showToast(`${detail.value.id} ditandai lunas`)
  detail.value = null
}
</script>

<template>
  <div class="mb-3 flex flex-wrap gap-2 px-3 pt-3 md:px-0" role="group" aria-label="Periode transaksi">
    <button v-for="option in [['today', 'Hari ini'], ['week', '7 hari'], ['custom', 'Rentang tanggal'], ['all', 'Semua tanggal']]" :key="option[0]" type="button" class="dt-chip min-h-11" :class="{ 'is-active': period === option[0] }" :aria-pressed="period === option[0]" @click="period = option[0]">{{ option[1] }}</button>
    <div v-if="period === 'custom'" class="flex w-full flex-wrap gap-3">
      <label class="min-w-0 text-label-sm text-on-surface">Dari tanggal<input v-model="startDate" type="date" :max="endDate || undefined" class="block min-h-11 max-w-full rounded-lg border border-line bg-sheet px-3 text-ink" /></label>
      <label class="min-w-0 text-label-sm text-on-surface">Sampai tanggal<input v-model="endDate" type="date" :min="startDate || undefined" class="block min-h-11 max-w-full rounded-lg border border-line bg-sheet px-3 text-ink" /></label>
      <p v-if="startDate && endDate && startDate > endDate" class="w-full text-error" role="alert">Tanggal akhir harus sesudah tanggal awal.</p>
    </div>
  </div>
  <p v-if="loadingReceipt" class="px-3 text-body-md text-on-surface-variant" role="status">Memuat struk...</p>
  <!-- Desktop riwayat (tabel dipertahankan) -->
  <div class="hidden md:block">
  <div class="flex flex-col gap-4">
    <header>
      <h1 class="text-headline-xl text-primary">Riwayat Transaksi</h1>
      <p class="body-measure text-body-md text-on-surface-variant">Pantau penjualan harian dan proses pembatalan bila perlu.</p>
    </header>

    <dl class="grid grid-cols-1 divide-y divide-surface-container-high rounded-2xl border border-outline-variant bg-surface-container-lowest sm:grid-cols-2 sm:divide-x lg:grid-cols-4 lg:divide-y-0">
      <div class="p-4">
        <dt class="text-label-sm uppercase tracking-wider text-on-surface-variant">Pendapatan</dt>
        <dd class="numeric mt-0.5 text-headline-lg text-primary">{{ formatCurrency(summary.revenue) }}</dd>
        <p class="text-label-sm text-on-surface-variant">dari transaksi lunas</p>
      </div>
      <div class="p-4">
        <dt class="text-label-sm uppercase tracking-wider text-on-surface-variant">Lunas</dt>
        <dd class="numeric mt-0.5 text-headline-lg text-secondary">{{ summary.lunas }}</dd>
        <p class="text-label-sm text-on-surface-variant">sudah dibayar</p>
      </div>
      <div class="p-4">
        <dt class="text-label-sm uppercase tracking-wider text-on-surface-variant">Belum lunas</dt>
        <dd class="numeric mt-0.5 text-headline-lg text-primary">{{ summary.unpaid }}</dd>
        <p class="text-label-sm text-on-surface-variant">menunggu pembayaran</p>
      </div>
      <div class="p-4">
        <dt class="text-label-sm uppercase tracking-wider text-on-surface-variant">Dibatalkan</dt>
        <dd class="numeric mt-0.5 text-headline-lg text-error">{{ summary.canceled }}</dd>
        <p class="text-label-sm text-on-surface-variant">tidak dihitung</p>
      </div>
    </dl>

    <div class="flex flex-col gap-3 rounded-2xl border border-outline-variant bg-surface-container-lowest p-4">
      <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div class="relative flex-1 sm:max-w-xs">
          <span class="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-[20px] text-outline">search</span>
          <input v-model="search" type="search" placeholder="Cari ID transaksi..." class="h-11 w-full rounded-xl bg-surface-container-low pl-10 pr-4 text-body-md focus:outline-none focus:ring-2 focus:ring-primary/20" aria-label="Cari transaksi" />
        </div>
        <div class="flex items-center overflow-x-auto rounded-xl bg-surface-container-low p-1 scrollbar-none">
          <button v-for="f in filters" :key="f.id" type="button" class="shrink-0 rounded-lg px-3 py-1.5 text-label-md transition-colors" :class="statusFilter === f.id ? 'bg-surface-container-lowest font-semibold text-primary shadow-sm' : 'text-on-surface-variant hover:text-on-surface'" @click="statusFilter = f.id">{{ f.label }}</button>
        </div>
      </div>

      <div class="overflow-x-auto">
        <table class="w-full min-w-[760px] border-collapse text-left">
          <thead>
            <tr class="border-b border-surface-container-high text-label-sm uppercase tracking-wider text-on-surface-variant">
              <th class="py-3 pr-3 font-semibold">ID</th><th class="px-3 py-3 font-semibold">Waktu</th><th class="px-3 py-3 font-semibold">Pelanggan</th><th class="px-3 py-3 font-semibold">Kasir</th><th class="px-3 py-3 font-semibold">Metode</th><th class="px-3 py-3 text-right font-semibold">Total</th><th class="px-3 py-3 font-semibold">Status</th><th class="py-3 pl-3 text-right font-semibold">Resi</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="t in filtered" :key="t.id" class="cursor-pointer border-b border-surface-container-low hover:bg-surface-container-low/60" @click="detail = t">
              <td class="py-3 pr-3 text-label-md font-semibold text-primary">{{ t.id }}</td>
              <td class="px-3 py-3 text-body-md text-on-surface-variant">{{ t.date }}<br /><span class="text-label-sm">{{ t.time }}</span></td>
              <td class="px-3 py-3 text-body-md text-on-surface">{{ t.customer }}</td>
              <td class="px-3 py-3 text-body-md text-on-surface-variant">{{ t.cashier }}</td>
              <td class="px-3 py-3 text-body-md text-on-surface-variant">{{ t.method }}</td>
              <td class="numeric px-3 py-3 text-right text-label-numeric-md text-primary">{{ formatCurrency(t.total) }}</td>
              <td class="px-3 py-3">
                <span class="inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-label-sm font-semibold" :class="statusKey(t.status) === 'lunas' ? 'bg-secondary-container text-on-secondary-fixed' : statusKey(t.status) === 'belum' ? 'bg-primary-container text-on-primary-container' : 'bg-error-container text-on-error-container'">
                  <span class="material-symbols-outlined text-[16px]">{{ statusIcon(t.status) }}</span>{{ meta(t.status).label }}
                </span>
              </td>
              <td class="py-3 pl-3 text-right">
                <button type="button" class="inline-flex min-h-[44px] items-center gap-1.5 rounded-lg border border-outline-variant px-3 text-label-sm font-semibold text-primary hover:bg-surface-container-low" @click.stop="openReceipt(t.id)">
                  <span class="material-symbols-outlined text-[18px]">receipt_long</span>Lihat
                </button>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-if="!filtered.length" class="py-10 text-center text-body-md text-on-surface-variant">Transaksi tidak ditemukan.</p>
      </div>
    </div>
  </div>
  </div>

  <!-- Mobile riwayat: kartu transaksi, bukan tabel lebar -->
  <div class="px-3 pt-3 md:hidden">
    <header>
      <h1 class="text-[20px] font-bold leading-tight tracking-tight text-ink">Riwayat transaksi</h1>
      <p class="mt-0.5 text-[12px] text-muted">Pantau penjualan harian dan proses pembatalan bila perlu.</p>
    </header>

    <dl class="mt-3 grid grid-cols-2 gap-2">
      <div class="dt-card px-3 py-2.5"><dt class="text-[11px] text-muted">Pendapatan</dt><dd class="dt-num text-[18px] font-extrabold leading-tight text-leaf">{{ formatCurrency(summary.revenue) }}</dd><p class="text-[10px] text-muted">dari transaksi lunas</p></div>
      <div class="dt-card px-3 py-2.5"><dt class="text-[11px] text-muted">Lunas</dt><dd class="dt-num text-[22px] font-extrabold leading-tight text-ink">{{ summary.lunas }}</dd><p class="text-[10px] text-muted">sudah dibayar</p></div>
      <div class="dt-card px-3 py-2.5"><dt class="text-[11px] text-muted">Belum lunas</dt><dd class="dt-num text-[22px] font-extrabold leading-tight text-saffron">{{ summary.unpaid }}</dd><p class="text-[10px] text-muted">menunggu pembayaran</p></div>
      <div class="dt-card px-3 py-2.5"><dt class="text-[11px] text-muted">Dibatalkan</dt><dd class="dt-num text-[22px] font-extrabold leading-tight text-chili">{{ summary.canceled }}</dd><p class="text-[10px] text-muted">tidak dihitung</p></div>
    </dl>

    <div class="relative mt-3">
      <span class="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-[20px] text-muted">search</span>
      <input v-model="search" type="search" placeholder="Cari ID transaksi" class="h-12 w-full rounded-xl border border-line bg-sheet pl-10 pr-4 text-[14px] text-ink focus:outline-none" aria-label="Cari transaksi" />
    </div>
    <nav class="mt-2 flex gap-2 overflow-x-auto pb-1 scrollbar-none" aria-label="Filter status">
      <button v-for="f in filters" :key="f.id" type="button" class="dt-chip shrink-0" :class="statusFilter === f.id ? 'is-active' : ''" :aria-pressed="statusFilter === f.id" @click="statusFilter = f.id">{{ f.label }}</button>
    </nav>

    <p v-if="!filtered.length" class="dt-card mt-3 px-4 py-10 text-center text-[13px] text-muted">Transaksi tidak ditemukan. Coba kata kunci atau filter lain.</p>
    <ul v-else class="dt-card mt-3 divide-y divide-line overflow-hidden">
      <li v-for="t in filtered" :key="t.id" class="px-3 py-2.5">
        <div class="flex items-start justify-between gap-2">
          <div class="min-w-0">
            <p class="dt-num truncate text-[14px] font-extrabold text-ink">{{ t.id }}</p>
            <p class="text-[11px] text-muted">{{ t.date }}, {{ t.time }}</p>
          </div>
          <span class="shrink-0 rounded-lg px-2 py-1 text-[10px] font-bold" :class="statusKey(t.status) === 'lunas' ? 'bg-leaf-soft text-leaf' : statusKey(t.status) === 'belum' ? 'bg-saffron-soft text-ink' : 'bg-chili-soft text-chili'">{{ meta(t.status).label }}</span>
        </div>
        <div class="mt-2 flex items-end justify-between gap-2">
          <div class="min-w-0">
            <p class="truncate text-[13px] font-semibold text-ink">{{ t.customer }}</p>
            <p class="truncate text-[11px] text-muted">{{ t.method }}, {{ t.items }} item, kasir {{ t.cashier }}</p>
          </div>
          <p class="dt-num shrink-0 text-[18px] font-extrabold text-leaf">{{ formatCurrency(t.total) }}</p>
        </div>
        <div class="mt-2 flex gap-2">
          <button type="button" class="flex min-h-[44px] flex-1 items-center justify-center gap-1 rounded-xl bg-leaf text-[12px] font-bold text-on-leaf" @click="openReceipt(t.id)">
            <span class="material-symbols-outlined text-[18px]">receipt_long</span>Lihat
          </button>
          <button type="button" class="flex min-h-[44px] flex-1 items-center justify-center gap-1 rounded-xl bg-paper text-[12px] font-bold text-ink" @click="detail = t">
            Detail<span class="material-symbols-outlined text-[18px]">chevron_right</span>
          </button>
        </div>
      </li>
    </ul>
  </div>

  <!-- Detail transaksi mobile -->
  <div v-if="detail" class="dt-sheet z-[60] md:hidden" @click.self="detail = null">
    <section class="dt-sheet-panel" role="dialog" aria-modal="true" aria-labelledby="trx-mobile-title">
      <div class="dt-handle"></div>
      <header class="flex items-center gap-2 px-3 pb-2 pt-1">
        <div class="min-w-0 flex-1">
          <h2 id="trx-mobile-title" class="text-[16px] font-bold tracking-tight text-ink">{{ detail.id }}</h2>
          <p class="truncate text-[12px] text-muted">{{ detail.date }}, {{ detail.time }}</p>
        </div>
        <button type="button" class="dt-icon-btn" aria-label="Tutup detail" @click="detail = null"><span class="material-symbols-outlined">close</span></button>
      </header>

      <div class="min-h-0 flex-1 space-y-3 overflow-y-auto px-3 pb-3 scrollbar-none">
        <div class="rounded-2xl bg-paper px-4 py-4">
          <p class="text-[13px] font-bold text-ink">{{ meta(detail.status).label }}</p>
          <p class="text-[12px] text-muted">{{ statusDesc[detail.status] }}</p>
          <div class="mt-3">
            <div class="flex items-center">
              <template v-for="(step, i) in stepIcons" :key="step">
                <span class="flex h-7 w-7 shrink-0 items-center justify-center rounded-full text-[11px] font-bold" :class="i < reached(detail.status) ? 'bg-leaf text-on-leaf' : 'bg-paper text-muted'">{{ i + 1 }}</span>
                <span v-if="i < 2" class="h-0.5 flex-1 rounded-full" :class="i < reached(detail.status) - 1 ? 'bg-leaf' : 'bg-line'"></span>
              </template>
            </div>
            <div class="mt-1.5 flex justify-between text-[10px] text-muted">
              <span v-for="step in stepIcons" :key="step">{{ step }}</span>
            </div>
          </div>
          <p class="mt-3 text-[12px] text-muted">Total transaksi</p>
          <p class="dt-num text-[30px] font-extrabold leading-none text-leaf">{{ formatCurrency(detail.total) }}</p>
        </div>

        <dl class="dt-card divide-y divide-line px-3 text-[13px]">
          <div v-for="row in [['Pelanggan', detail.customer], ['Metode', detail.method], ['Jumlah item', detail.items], ['Kasir', detail.cashier]]" :key="row[0]" class="flex items-center justify-between gap-3 py-2.5">
            <dt class="text-muted">{{ row[0] }}</dt><dd class="text-right font-semibold text-ink">{{ row[1] }}</dd>
          </div>
        </dl>

        <div v-if="detail.status === 'Belum Lunas'" class="dt-card border-leaf/20 bg-leaf-soft p-3">
          <p class="mb-2 flex items-center gap-1.5 text-[13px] font-bold text-ink"><span class="material-symbols-outlined text-[18px] text-leaf">schedule</span>Menunggu pembayaran</p>
          <button type="button" class="dt-primary-btn w-full" @click="markPaid"><span class="material-symbols-outlined text-[20px]">check_circle</span>Tandai lunas</button>
        </div>

        <div v-if="detail.status !== 'Dibatalkan'" class="dt-card border-chili/20 bg-chili-soft p-3">
          <p class="mb-2 flex items-center gap-1.5 text-[13px] font-bold text-ink"><span class="material-symbols-outlined text-[18px] text-chili">warning</span>Batalkan transaksi</p>
          <label class="mb-1.5 block text-[11px] text-muted" for="void-reason-mobile">Alasan pembatalan</label>
          <textarea id="void-reason-mobile" v-model="voidReason" rows="2" placeholder="mis. salah input pesanan" class="w-full resize-none rounded-xl border border-line bg-sheet p-3 text-[14px] text-ink focus:outline-none"></textarea>
          <button type="button" class="mt-2 flex min-h-[48px] w-full items-center justify-center rounded-xl bg-chili px-4 text-[13px] font-bold text-white" @click="doVoid">Batalkan transaksi</button>
        </div>
        <p v-else class="dt-card px-3 py-4 text-[12px] text-muted">Transaksi ini dibatalkan dan tidak dihitung dalam pendapatan.</p>
      </div>
    </section>
  </div>

  <!-- Detail transaksi + pembatalan -->
  <Transition name="drawer">
    <div v-if="detail" class="fixed inset-0 z-50 hidden justify-end bg-[rgb(23_51_44/0.45)] backdrop-blur-sm md:flex" @click.self="detail = null">
    <aside class="flex h-full w-full max-w-md flex-col bg-surface-container-lowest shadow-2xl" role="dialog" aria-modal="true" aria-labelledby="trx-title">
      <header class="flex items-start justify-between gap-3 border-b border-surface-container-high px-4 py-4 sm:px-6 sm:py-5">
        <div class="min-w-0">
          <h2 id="trx-title" class="text-headline-md text-primary">{{ detail.id }}</h2>
          <p class="truncate text-label-sm text-on-surface-variant">{{ detail.date }} · {{ detail.time }}</p>
        </div>
        <button type="button" class="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg text-on-surface-variant transition-colors hover:bg-surface-container" aria-label="Tutup" @click="detail = null"><span class="material-symbols-outlined">close</span></button>
      </header>
      <div class="flex-1 space-y-5 overflow-y-auto px-4 py-4 scrollbar-none sm:px-6 sm:py-5">
        <!-- Total yang memimpin -->
        <div class="rounded-2xl bg-surface-container-low px-5 py-5">
          <p class="text-headline-md text-primary">{{ meta(detail.status).label }}</p>
          <p class="mt-0.5 text-body-md text-on-surface-variant">{{ statusDesc[detail.status] }}</p>

          <div class="mt-4">
            <div class="flex items-center">
              <template v-for="(step, i) in stepIcons" :key="step">
                <span class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-[11px] font-bold" :class="i < reached(detail.status) ? 'bg-secondary-container text-on-secondary-fixed' : 'bg-primary-container text-on-primary-container'">{{ i + 1 }}</span>
                <span v-if="i < 2" class="h-0.5 flex-1 rounded-full" :class="i < reached(detail.status) - 1 ? 'bg-secondary-container' : 'bg-primary-container'"></span>
              </template>
            </div>
            <div class="mt-1.5 flex justify-between text-label-sm text-on-surface-variant">
              <span v-for="step in stepIcons" :key="step">{{ step }}</span>
            </div>
          </div>

          <p class="mt-4 text-label-sm text-on-surface-variant">Total transaksi</p>
          <p class="numeric mt-0.5 text-headline-xl text-primary">{{ formatCurrency(detail.total) }}</p>
        </div>

        <dl class="divide-y divide-surface-container-high text-body-md">
          <div class="flex items-center justify-between gap-3 py-2.5"><dt class="text-on-surface-variant">Pelanggan</dt><dd class="text-right font-semibold text-primary">{{ detail.customer }}</dd></div>
          <div class="flex items-center justify-between gap-3 py-2.5"><dt class="text-on-surface-variant">Metode</dt><dd class="text-right font-semibold text-primary">{{ detail.method }}</dd></div>
          <div class="flex items-center justify-between gap-3 py-2.5"><dt class="text-on-surface-variant">Jumlah item</dt><dd class="numeric text-right font-semibold text-primary">{{ detail.items }}</dd></div>
          <div class="flex items-center justify-between gap-3 py-2.5"><dt class="text-on-surface-variant">Kasir</dt><dd class="text-right font-semibold text-primary">{{ detail.cashier }}</dd></div>
        </dl>

        <div v-if="detail.status === 'Belum Lunas'" class="flex flex-col gap-2 rounded-xl border border-secondary/20 bg-secondary-fixed/30 p-4">
          <p class="flex items-center gap-1.5 text-label-md font-semibold text-on-secondary-fixed"><span class="material-symbols-outlined text-[18px]">schedule</span>Menunggu pembayaran</p>
          <button type="button" class="flex min-h-[44px] w-full items-center justify-center gap-2 rounded-xl bg-secondary-container text-label-md text-on-secondary-fixed transition-colors hover:brightness-105" @click="markPaid">
            <span class="material-symbols-outlined text-[20px]">check_circle</span>Tandai Lunas
          </button>
        </div>

        <div v-if="detail.status !== 'Dibatalkan'" class="rounded-xl border border-error/20 bg-error-container/30 p-4">
          <p class="mb-2 flex items-center gap-1.5 text-label-md font-semibold text-on-error-container"><span class="material-symbols-outlined text-[18px]">warning</span>Batalkan transaksi</p>
          <label class="mb-1.5 block text-label-sm text-on-surface-variant" for="void-reason">Alasan pembatalan</label>
          <textarea id="void-reason" v-model="voidReason" rows="2" placeholder="Contoh: salah input pesanan" class="w-full resize-none rounded-lg bg-surface-container-lowest p-3 text-body-md focus:outline-none focus:ring-2 focus:ring-error/30"></textarea>
          <button type="button" class="mt-3 flex min-h-[44px] w-full items-center justify-center rounded-xl bg-error text-label-md text-on-error shadow-md transition-colors hover:brightness-110" @click="doVoid">Batalkan Transaksi</button>
        </div>
        <p v-else class="rounded-xl bg-surface-container-low p-4 text-label-md text-on-surface-variant">Transaksi ini dibatalkan dan tidak dihitung dalam pendapatan.</p>
      </div>
    </aside>
    </div>
  </Transition>

  <ReceiptModal v-if="receipt" :receipt="receipt" @close="receipt = null" />
</template>
