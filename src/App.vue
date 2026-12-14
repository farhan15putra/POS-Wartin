<script setup>
import { computed, onMounted, watch } from 'vue'
import { route, navigate } from './lib/router'
import { canAccess, defaultRoute, login, user, toast } from './lib/store'
import { api, backendOnline } from './lib/api'
import { loadRemoteData } from './lib/sync'
import AppShell from './components/AppShell.vue'
import LoginView from './views/LoginView.vue'
import ForgotView from './views/ForgotView.vue'
import KasirView from './views/KasirView.vue'
import MenuAdminView from './views/MenuAdminView.vue'
import KategoriView from './views/KategoriView.vue'
import DiskonView from './views/DiskonView.vue'
import RiwayatView from './views/RiwayatView.vue'
import StokBahanView from './views/StokBahanView.vue'
import StokOpnameView from './views/StokOpnameView.vue'
import BarangMasukView from './views/BarangMasukView.vue'
import PlaceholderView from './views/PlaceholderView.vue'
import PenggunaView from './views/PenggunaView.vue'
import PengaturanView from './views/PengaturanView.vue'
import ProfilView from './views/ProfilView.vue'
import DashboardView from './views/DashboardView.vue'

const views = {
  dashboard: DashboardView,
  kasir: KasirView,
  menu: MenuAdminView,
  kategori: KategoriView,
  diskon: DiskonView,
  riwayat: RiwayatView,
  stok: StokBahanView,
  'barang-masuk': BarangMasukView,
  'stok-opname': StokOpnameView,
  pengguna: PenggunaView,
  pengaturan: PengaturanView,
  profil: ProfilView,
}

const currentView = computed(() => views[route.value] || PlaceholderView)

function allowedRoute() {
  return !user.value || canAccess(user.value.role, route.value)
}

watch([route, user], ([currentRoute, currentUser]) => {
  if (currentUser && !canAccess(currentUser.role, currentRoute)) {
    navigate(defaultRoute(currentUser.role))
    return
  }
  window.scrollTo({ top: 0 })
}, { immediate: true })

onMounted(async () => {
  try {
    const session = await api.me()
    if (session?.user) {
      login(session.user)
      await loadRemoteData()
      return
    }
  } catch { /* server lokal belum jalan */ }
  try {
    await api.health()
    backendOnline.value = true
  } catch {
    backendOnline.value = false
  }
})
</script>

<template>
  <template v-if="!user">
    <ForgotView v-if="route === 'lupa-password'" />
    <LoginView v-else />
  </template>
  <AppShell v-else-if="allowedRoute()">
    <Transition name="view" mode="out-in">
      <div :key="route" class="min-w-0">
        <component :is="currentView" />
      </div>
    </Transition>
  </AppShell>
  <div v-else class="p-6 text-center text-body-md text-on-surface-variant">Mengalihkan ke halaman sesuai hak akses...</div>

  <Transition name="toast">
    <div
      v-if="toast"
      class="fixed bottom-[calc(84px+env(safe-area-inset-bottom,0px))] left-1/2 z-[80] max-w-[calc(100vw-2rem)] -translate-x-1/2 rounded-xl bg-ink px-4 py-3 text-center text-[13px] font-semibold text-paper shadow-lg md:bottom-5"
      role="status"
    >{{ toast }}</div>
  </Transition>
</template>
