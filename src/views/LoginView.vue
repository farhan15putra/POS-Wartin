<script setup>
import { ref } from 'vue'
import { navigate } from '../lib/router'
import { login } from '../lib/store'
import { store } from '../mocks/data'
import { api, backendOnline } from '../lib/api'
import { loadRemoteData } from '../lib/sync'
import { ROLE_INFO, ROLE_LABELS } from '../lib/roles'
import { theme, toggleTheme } from '../lib/theme'
import logoWithBg from '../assets/with-bg.webp'

const accounts = {
  admin: { name: 'Admin', role: 'admin', roleLabel: 'Admin', initials: 'AD', terminal: 'Terminal Admin' },
  kasir: { name: 'Kasir', role: 'kasir', roleLabel: 'Kasir', initials: 'KS', terminal: 'Terminal Kasir' },
  'staf-gudang': { name: 'Staf Gudang', role: 'staf-gudang', roleLabel: 'Staf Gudang', initials: 'SG', terminal: 'Terminal Gudang' },
}

const username = ref('kasir')
const password = ref('wartin123')
const showPass = ref(false)
const remember = ref(true)
const error = ref('')
const selectedRole = ref('kasir')
const roleCards = Object.entries(ROLE_INFO).map(([role, info]) => ({ role, ...info, label: ROLE_LABELS[role] }))

function selectRole(role) {
  selectedRole.value = role
  username.value = ROLE_INFO[role].username
  password.value = 'wartin123'
  error.value = ''
}

async function submit() {
  error.value = ''
  if (!username.value.trim() || !password.value) {
    error.value = 'Username dan password wajib diisi.'
    return
  }
  if (backendOnline.value) {
    try {
      const session = await api.login(username.value.trim(), password.value)
      login(session.user)
      await loadRemoteData()
      return
    } catch (e) {
      error.value = e.message || 'Gagal masuk. Periksa username dan kata sandi.'
      return
    }
  }
  // Fallback tanpa server: akun demo seperti sebelumnya.
  const account = accounts[username.value.trim().toLowerCase()]
  if (!account || password.value !== 'wartin123') {
    error.value = 'Username harus admin, kasir, atau staf-gudang. Password wajib diisi.'
    return
  }
  login(account)
}
</script>

<template>
  <main class="flex min-h-[100dvh] items-center justify-center bg-paper px-4 py-[calc(24px+env(safe-area-inset-top,0px))] pb-[calc(24px+env(safe-area-inset-bottom,0px))]">
    <div class="w-full max-w-[420px]">
      <section class="dt-card overflow-hidden">
        <header class="flex items-center gap-3 border-b border-line px-4 py-3">
          <img :src="logoWithBg" :alt="store.name" class="h-10 w-auto rounded-lg bg-sheet p-1" />
          <div class="min-w-0 flex-1">
            <p class="text-[11px] text-muted">Terminal kasir</p>
            <h1 class="truncate text-[16px] font-bold text-ink">Masuk ke {{ store.name }}</h1>
          </div>
          <button type="button" class="dt-icon-btn shrink-0" :aria-label="theme === 'dark' ? 'Gunakan tema terang' : 'Gunakan tema gelap'" @click="toggleTheme">
            <span class="material-symbols-outlined text-[20px]">{{ theme === 'dark' ? 'light_mode' : 'dark_mode' }}</span>
          </button>
          <span class="h-9 w-1 shrink-0 rounded-full bg-leaf" aria-hidden="true"></span>
        </header>

        <div class="p-4">
          <p class="text-[12px] text-muted">Pilih peran untuk mengisi akun demo.</p>
          <div role="group" aria-label="Pilih peran" class="mt-3 grid grid-cols-3 gap-2">
            <button
              v-for="card in roleCards"
              :key="card.role"
              type="button"
              class="flex min-h-[62px] flex-col items-center justify-center gap-1 rounded-xl border px-1 transition-colors"
              :class="selectedRole === card.role ? 'border-leaf bg-leaf-soft text-leaf' : 'border-line bg-paper text-muted'"
              :aria-pressed="selectedRole === card.role"
              @click="selectRole(card.role)"
            >
              <span class="material-symbols-outlined text-[20px]">{{ card.icon }}</span>
              <span class="truncate text-[11px] font-bold">{{ card.label }}</span>
            </button>
          </div>
          <p class="mt-2 text-[11px] text-muted">{{ ROLE_INFO[selectedRole].description }}</p>

          <form class="mt-4 space-y-3" @submit.prevent="submit">
            <label class="block">
              <span class="mb-1 block text-[12px] font-semibold text-ink">Username</span>
              <span class="relative flex items-center">
                <span class="material-symbols-outlined pointer-events-none absolute left-3 text-[20px] text-muted">person</span>
                <input
                  id="username-mobile"
                  v-model="username"
                  type="text"
                  autocomplete="username"
                  placeholder="admin, kasir, atau staf-gudang"
                  class="h-12 w-full rounded-xl border border-line bg-paper pl-10 pr-3 text-[14px] text-ink placeholder:text-muted focus:border-leaf focus:outline-none"
                />
              </span>
            </label>

            <label class="block">
              <span class="mb-1 block text-[12px] font-semibold text-ink">Password</span>
              <span class="relative flex items-center">
                <span class="material-symbols-outlined pointer-events-none absolute left-3 text-[20px] text-muted">lock</span>
                <input
                  id="password-mobile"
                  v-model="password"
                  :type="showPass ? 'text' : 'password'"
                  autocomplete="current-password"
                  placeholder="Masukkan kata sandi"
                  class="h-12 w-full rounded-xl border bg-paper pl-10 pr-12 text-[14px] text-ink placeholder:text-muted focus:outline-none"
                  :class="error ? 'border-chili' : 'border-line focus:border-leaf'"
                />
                <button type="button" class="absolute right-0 flex h-12 w-12 items-center justify-center text-muted" aria-label="Tampilkan atau sembunyikan kata sandi" @click="showPass = !showPass">
                  <span class="material-symbols-outlined text-[20px]">{{ showPass ? 'visibility_off' : 'visibility' }}</span>
                </button>
              </span>
            </label>

            <p v-if="error" class="rounded-xl border border-chili/20 bg-chili-soft px-3 py-2 text-[12px] font-semibold text-chili" role="alert">{{ error }}</p>

            <div class="flex items-center justify-between gap-2">
              <label class="flex min-h-[44px] cursor-pointer items-center gap-2">
                <input v-model="remember" type="checkbox" class="h-5 w-5 accent-leaf" />
                <span class="text-[12px] text-muted">Ingat perangkat ini</span>
              </label>
              <button type="button" class="min-h-[44px] px-1 text-[12px] font-bold text-leaf" @click="navigate('lupa-password')">Lupa password?</button>
            </div>

            <button type="submit" class="dt-primary-btn h-[50px] w-full text-[15px]">Masuk</button>
          </form>

          <p class="mt-4 border-t border-line pt-3 text-[11px] text-muted">Kata sandi demo: <span class="font-semibold text-ink">wartin123</span>. Ganti setelah masuk.</p>
        </div>
      </section>
      <p class="mt-3 text-center text-[11px] text-muted">© 2026 {{ store.name }}, {{ store.address }}</p>
    </div>
  </main>
</template>
