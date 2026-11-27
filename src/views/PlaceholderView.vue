<script setup>
import { route } from '../lib/router'

const titles = {
  dashboard: 'Dashboard', laporan: 'Laporan', akun: 'Akun & Hak Akses', pengaturan: 'Pengaturan Toko', 'riwayat-saya': 'Riwayat Saya', 'profil': 'Profil Saya', 'pengguna': 'Kelola Akun',
}
</script>

<template>
  <div class="surface-panel flex min-h-[60vh] flex-col items-start justify-center rounded-2xl p-10">
    <span class="material-symbols-outlined text-[48px] text-outline">construction</span>
    <h1 class="mt-4 text-headline-xl text-primary">{{ titles[route] || 'Halaman' }}</h1>
    <p class="body-measure mt-1 text-body-md text-on-surface-variant">Halaman ini belum tersedia. Pilih menu lain dari sidebar untuk melanjutkan.</p>
  </div>
</template>
