<script setup>
import { computed, ref, watch } from 'vue'
import { api, backendOnline } from '../lib/api'
import { formatCurrency } from '../lib/format'
import { navigate } from '../lib/router'

const report = ref(null)
const loading = ref(false)
const error = ref('')
const period = ref('all')
const periods = [{ id: '7', label: '7 hari' }, { id: '30', label: '30 hari' }, { id: 'all', label: 'Semua' }]
const history = computed(() => {
  if (!report.value) return []
  if (period.value === 'all') return report.value.history.filter((row) => row.paidCount || row.unpaid || row.cancelledCount || row.purchases)
  const cutoff = new Date(`${report.value.today.date}T00:00:00Z`)
  cutoff.setUTCDate(cutoff.getUTCDate() - Number(period.value) + 1)
  const start = cutoff.toISOString().slice(0, 10)
  return report.value.history.filter((row) => (!start || row.date >= start) && (row.paidCount || row.unpaid || row.cancelledCount || row.purchases))
})
const displayDate = (date) => new Intl.DateTimeFormat('id-ID', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'Asia/Jakarta' }).format(new Date(`${date}T00:00:00+07:00`))

async function load() {
  if (!backendOnline.value || loading.value) return
  loading.value = true
  error.value = ''
  try {
    report.value = await api.finance()
  } catch (e) {
    report.value = null
    error.value = e.message
  } finally {
    loading.value = false
  }
}

watch(backendOnline, load, { immediate: true })
</script>

<template>
  <div class="space-y-5 px-3 pt-3 text-ink md:px-6 md:pt-6">
    <header class="flex flex-wrap items-start justify-between gap-3">
      <div class="min-w-0">
        <h1 class="text-headline-xl font-bold">Dashboard keuangan</h1>
        <p class="mt-1 text-body-md text-muted">Ringkasan toko dan riwayat harian. Tanggal mengikuti WIB.</p>
      </div>
      <button v-if="backendOnline" type="button" class="dt-icon-btn disabled:opacity-50" :disabled="loading" aria-label="Perbarui keuangan" @click="load">
        <span class="material-symbols-outlined" aria-hidden="true">refresh</span>
      </button>
    </header>

    <section v-if="!backendOnline" class="dt-card p-6" role="status">
      <h2 class="text-headline-sm font-bold">Hubungkan ke server toko</h2>
      <p class="mt-2 text-body-md text-muted">Dashboard hanya memakai catatan server. Data keuangan tidak ditampilkan dari akun demo lokal.</p>
    </section>
    <p v-else-if="loading" class="dt-card p-6 text-body-md text-muted" role="status">Memuat penjualan dan belanja toko...</p>
    <section v-else-if="error" class="dt-card space-y-3 p-5">
      <p class="text-body-md text-chili" role="alert">Keuangan gagal dimuat: {{ error }}</p>
      <button type="button" class="dt-primary-btn px-5" @click="load">Coba lagi</button>
    </section>
    <template v-else-if="report">
      <section class="dt-card p-4 md:p-6" aria-labelledby="today-heading">
        <h2 id="today-heading" class="text-body-lg font-bold">Hari ini, {{ displayDate(report.today.date) }}</h2>
        <div class="mt-5 grid min-w-0 gap-6 lg:grid-cols-2">
          <div class="min-w-0">
            <p class="text-body-md text-muted">Penjualan lunas</p>
            <p class="numeric mt-1 break-words font-display text-4xl font-extrabold tracking-tight md:text-5xl">{{ formatCurrency(report.today.revenue) }}</p>
            <p class="mt-2 text-body-md text-muted">{{ report.today.paidCount }} transaksi lunas</p>
          </div>
          <dl class="space-y-3 text-body-md">
            <div class="flex flex-wrap justify-between gap-2">
              <dt class="text-muted">Belanja barang diterima</dt>
              <dd class="numeric font-semibold">{{ formatCurrency(report.today.purchases) }}</dd>
            </div>
            <div class="flex flex-wrap justify-between gap-2">
              <dt class="text-muted">Selisih tercatat</dt>
              <dd class="numeric font-bold" :class="report.today.balance < 0 ? 'text-chili' : 'text-ink'">{{ formatCurrency(report.today.balance) }}</dd>
            </div>
            <div class="flex flex-wrap justify-between gap-2">
              <dt class="text-muted">Belum lunas</dt>
              <dd class="numeric font-semibold">{{ formatCurrency(report.today.unpaid) }}</dd>
            </div>
          </dl>
        </div>
        <p class="mt-5 max-w-prose text-body-sm leading-relaxed text-muted">Selisih = penjualan lunas dikurangi nilai barang diterima. Bukan laba bersih atau saldo kas: HPP, gaji, biaya operasional, dan pembayaran supplier belum dicatat. Keuntungan belum dapat dihitung.</p>
      </section>

      <section aria-labelledby="history-heading" class="space-y-3">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <h2 id="history-heading" class="text-headline-sm font-bold">Riwayat keuangan harian</h2>
          <div class="flex flex-wrap gap-2" role="group" aria-label="Periode riwayat">
            <button v-for="option in periods" :key="option.id" type="button" class="min-h-11 rounded-lg border border-line px-3 text-body-sm font-semibold transition-colors hover:bg-leaf-soft active:bg-leaf-soft" :class="period === option.id ? 'bg-leaf-soft text-ink' : 'bg-sheet text-muted'" :aria-pressed="period === option.id" @click="period = option.id">{{ option.label }}</button>
          </div>
        </div>
        <div v-if="!history.length" class="dt-card p-6">
          <p class="text-body-lg font-bold">Belum ada catatan pada periode ini</p>
          <p class="mt-2 text-body-md text-muted">Transaksi dan penerimaan barang akan muncul di sini setelah dicatat.</p>
          <button type="button" class="dt-primary-btn mt-4 px-5" @click="navigate('kasir')">Buka kasir</button>
        </div>
        <ul v-else class="dt-card divide-y divide-line">
          <li v-for="row in history" :key="row.date" class="grid min-w-0 gap-3 p-4 md:grid-cols-4 md:gap-5">
            <div class="min-w-0">
              <h3 class="text-body-md font-bold">{{ displayDate(row.date) }}</h3>
              <p class="mt-1 text-body-sm text-muted">{{ row.paidCount }} lunas, {{ row.cancelledCount }} dibatalkan</p>
              <p v-if="row.unpaid" class="mt-1 text-body-sm text-muted">Belum lunas: {{ formatCurrency(row.unpaid) }}</p>
            </div>
            <dl v-for="metric in [{ key: 'revenue', label: 'Penjualan lunas' }, { key: 'purchases', label: 'Barang diterima' }, { key: 'balance', label: 'Selisih tercatat' }]" :key="metric.key" class="flex min-w-0 flex-wrap justify-between gap-1 text-body-md md:block">
              <dt class="text-muted md:text-body-sm">{{ metric.label }}</dt>
              <dd class="numeric break-words font-semibold md:mt-1" :class="metric.key === 'balance' && row.balance < 0 ? 'text-chili' : 'text-ink'">{{ formatCurrency(row[metric.key]) }}</dd>
            </dl>
          </li>
        </ul>
      </section>
      <div class="flex flex-wrap gap-3 pb-4">
        <button type="button" class="min-h-11 rounded-lg border border-line bg-sheet px-4 text-body-md font-semibold hover:bg-leaf-soft" @click="navigate('riwayat')">Lihat transaksi</button>
        <button type="button" class="min-h-11 rounded-lg border border-line bg-sheet px-4 text-body-md font-semibold hover:bg-leaf-soft" @click="navigate('barang-masuk')">Lihat barang masuk</button>
      </div>
    </template>
  </div>
</template>
