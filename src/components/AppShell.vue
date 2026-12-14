<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { route, navigate } from '../lib/router'
import { currentUser, navSections, store } from '../mocks/data'
import { canAccess, logout, user } from '../lib/store'
import { api, backendOnline } from '../lib/api'
import { ROLE_LABELS } from '../lib/roles'
import { theme, toggleTheme } from '../lib/theme'
import logo from '../assets/without-bg.webp'

const open = ref(false)
const clock = ref('')
let timer

function tick() {
  clock.value = new Intl.DateTimeFormat('id-ID', { hour: '2-digit', minute: '2-digit', hour12: false }).format(new Date()) + ' WIB'
}

const visibleSections = computed(() => navSections
  .map((section) => ({ ...section, items: section.items.filter((item) => canAccess(user.value?.role, item.id)) }))
  .filter((section) => section.items.length))

const shortLabels = { dashboard: 'Beranda', kasir: 'Kasir', menu: 'Menu', stok: 'Stok', riwayat: 'Riwayat', kategori: 'Kategori', diskon: 'Promo', 'barang-masuk': 'Barang masuk', 'stok-opname': 'Opname' }

const mobileNav = computed(() => {
  const allowed = navSections.flatMap((section) => section.items)
    .filter((item) => canAccess(user.value?.role, item.id))
    .map((item) => ({ ...item, label: shortLabels[item.id] || item.label }))
  const preferred = (user.value?.role === 'owner' ? ['dashboard', 'kasir', 'stok', 'riwayat'] : ['kasir', 'menu', 'stok', 'riwayat'])
    .map((id) => allowed.find((item) => item.id === id))
    .filter(Boolean)
  return preferred.length >= 2 ? preferred : allowed.slice(0, 4)
})

function go(id) {
  navigate(id)
  open.value = false
}

async function signOut() {
  if (backendOnline.value) await api.logout().catch(() => {})
  logout()
}

onMounted(() => {
  tick()
  timer = setInterval(tick, 15000)
})
onUnmounted(() => clearInterval(timer))
</script>

<template>
  <div class="flex min-h-screen min-w-0 bg-surface">
    <!-- Sidebar -->
    <aside
      class="fixed inset-y-0 left-0 z-40 flex w-64 flex-col bg-sidebar text-on-sidebar transition-[transform,opacity] duration-300 ease-out will-change-transform lg:sticky lg:top-0 lg:h-screen lg:translate-x-0"
      :class="open ? 'translate-x-0' : '-translate-x-full'"
      aria-label="Navigasi utama"
    >
      <div class="px-5 pb-5 pt-5">
        <img :src="logo" :alt="store.name" class="h-auto w-40" />
        <p class="mt-2 text-label-sm font-medium text-sidebar-muted">{{ store.tagline }}</p>
      </div>

      <nav class="flex-1 space-y-6 overflow-y-auto px-3 pb-4 scrollbar-none">
        <div v-for="section in visibleSections" :key="section.label">
          <p class="px-3 pb-1.5 text-[11px] font-bold uppercase tracking-widest text-sidebar-muted">{{ section.label }}</p>
          <button
            v-for="item in section.items"
            :key="item.id"
            type="button"
            class="flex w-full items-center gap-3 rounded-xl px-3 py-2.5 text-left text-body-md font-medium transition-colors"
            :class="route === item.id ? 'border-2 border-transparent bg-sidebar-active font-bold text-on-sidebar-active' : 'border-2 border-transparent text-sidebar-muted hover:bg-white/10 hover:text-on-sidebar'"
            @click="go(item.id)"
          >
            <span class="material-symbols-outlined text-[20px]">{{ item.icon }}</span>
            <span>{{ item.label }}</span>
          </button>
        </div>
      </nav>

      <div class="flex items-center gap-3 border-t border-sidebar-muted/20 px-4 py-4">
        <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-sidebar-active text-label-md font-bold text-on-sidebar-active">{{ (user?.initials || currentUser.initials) }}</span>
        <span class="min-w-0 flex-1">
          <span class="block truncate text-label-md font-semibold">{{ user?.name || currentUser.name }}</span>
          <span class="block truncate text-label-sm text-sidebar-muted">{{ ROLE_LABELS[user?.role] || user?.roleLabel || user?.role || currentUser.role }}</span>
        </span>
        <button type="button" class="rounded-lg p-2 text-sidebar-muted hover:bg-white/10 hover:text-on-sidebar" aria-label="Keluar" @click="signOut">
          <span class="material-symbols-outlined text-[20px]">logout</span>
        </button>
      </div>
    </aside>

    <Transition name="scrim">
      <div v-if="open" class="fixed inset-0 z-30 bg-black/40 lg:hidden" @click="open = false"></div>
    </Transition>

    <!-- Main column -->
    <div class="flex min-w-0 flex-1 flex-col overflow-x-clip">
      <!-- Mobile top bar: compact, safe-area aware, one-hand reachable -->
      <header
        class="sticky top-0 z-20 flex items-center gap-2 border-b border-line bg-paper px-3 md:hidden"
        style="padding-top: env(safe-area-inset-top, 0px)"
      >
        <button type="button" class="dt-icon-btn" aria-label="Buka navigasi" @click="open = true">
          <span class="material-symbols-outlined">menu</span>
        </button>
        <span class="min-w-0 flex-1">
          <span class="block truncate font-display text-[15px] font-extrabold leading-tight tracking-tight text-ink">{{ store.name }}</span>
        </span>
        <span v-if="!backendOnline" class="shrink-0 rounded-lg bg-saffron-soft px-2 py-1 text-[10px] font-bold text-ink">Lokal</span>
        <button type="button" class="dt-icon-btn shrink-0" :aria-label="theme === 'dark' ? 'Gunakan tema terang' : 'Gunakan tema gelap'" @click="toggleTheme">
          <span class="material-symbols-outlined text-[20px]">{{ theme === 'dark' ? 'light_mode' : 'dark_mode' }}</span>
        </button>
        <button type="button" class="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-leaf-soft text-label-md font-bold text-leaf" aria-label="Buka profil" @click="go('profil')">{{ user?.initials || currentUser.initials }}</button>
      </header>

      <header class="sticky top-0 z-20 hidden min-w-0 items-center justify-between gap-3 border-b border-surface-container-high bg-surface-container-lowest px-4 py-3 md:flex lg:px-6">
        <div class="flex min-w-0 flex-1 items-center gap-3">
          <button type="button" class="flex h-11 w-11 shrink-0 items-center justify-center rounded-lg text-on-surface-variant hover:bg-surface-container lg:hidden" aria-label="Buka navigasi" @click="open = true">
            <span class="material-symbols-outlined">menu</span>
          </button>
          <span class="truncate text-label-md font-semibold text-on-surface">{{ store.name }}</span>
        </div>
        <div class="flex shrink-0 items-center gap-3">
          <button type="button" class="flex h-11 w-11 items-center justify-center rounded-lg text-on-surface-variant hover:bg-surface-container" :aria-label="theme === 'dark' ? 'Gunakan tema terang' : 'Gunakan tema gelap'" @click="toggleTheme">
            <span class="material-symbols-outlined text-[20px]">{{ theme === 'dark' ? 'light_mode' : 'dark_mode' }}</span>
          </button>
          <span class="hidden items-center gap-1.5 rounded-xl bg-surface-container-low px-3 py-2 text-label-md font-semibold text-on-surface sm:flex">
            <span class="material-symbols-outlined text-[18px] text-outline">schedule</span>
            <span class="numeric">{{ clock }}</span>
          </span>
          <span class="flex items-center gap-2">
            <button type="button" class="flex h-9 w-9 items-center justify-center rounded-full bg-primary text-label-md font-bold text-on-primary" aria-label="Buka profil" @click="go('profil')">{{ (user?.initials || currentUser.initials) }}</button>
            <span class="hidden text-left sm:block">
              <span class="block text-label-md font-semibold leading-tight">{{ user?.name || currentUser.name }}</span>
              <span class="block text-label-sm leading-tight text-on-surface-variant">{{ ROLE_LABELS[user?.role] || user?.roleLabel || user?.role || currentUser.role }}</span>
            </span>
          </span>
        </div>
      </header>

      <main class="min-w-0 flex-1 px-0 pb-[calc(72px+env(safe-area-inset-bottom,0px))] pt-0 sm:px-4 sm:pb-5 sm:pt-5 lg:px-6">
        <div class="mx-auto w-full max-w-[1280px]">
          <slot />
        </div>
      </main>

      <!-- Mobile bottom navigation -->
      <nav class="fixed inset-x-0 bottom-0 z-30 flex items-stretch border-t border-line bg-sheet px-1 pt-1 md:hidden" style="padding-bottom: env(safe-area-inset-bottom, 0px)" aria-label="Navigasi bawah">
        <button
          v-for="item in mobileNav"
          :key="item.id"
          type="button"
          class="flex min-h-[56px] flex-1 flex-col items-center justify-center gap-0.5 rounded-xl text-[11px] font-semibold"
          :class="route === item.id ? 'bg-leaf-soft text-leaf' : 'text-muted'"
          :aria-current="route === item.id ? 'page' : undefined"
          @click="go(item.id)"
        >
          <span class="material-symbols-outlined text-[21px]">{{ item.icon }}</span>
          <span class="truncate">{{ item.label }}</span>
        </button>
        <button type="button" class="flex min-h-[56px] flex-1 flex-col items-center justify-center gap-0.5 rounded-xl text-[11px] font-semibold text-muted" @click="open = true">
          <span class="material-symbols-outlined text-[21px]">more_horiz</span>
          <span>Lainnya</span>
        </button>
      </nav>
    </div>
  </div>
</template>
