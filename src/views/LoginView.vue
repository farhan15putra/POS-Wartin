<script setup>
import { ref } from 'vue'
import { navigate } from '../lib/router'
import { login } from '../lib/store'
import { store } from '../mocks/data'
import { api, backendOnline } from '../lib/api'
import { loadRemoteData } from '../lib/sync'
import { ROLE_INFO, ROLE_LABELS } from '../lib/roles'
import { theme, toggleTheme } from '../lib/theme'
import logo from '../assets/without-bg.webp'
import loginSplash from '../assets/login-splash.png'

const accounts = {
  owner: { name: 'Owner', role: 'owner', roleLabel: 'Owner', initials: 'OW', terminal: 'Terminal Owner' },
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
    error.value = 'Akun demo: owner, admin, kasir, atau staf-gudang. Password: wartin123.'
    return
  }
  login(account)
}
</script>

<template>
  <main class="flex min-h-[100dvh] items-center justify-center bg-canvas p-3 sm:p-4 md:p-5">
    <div class="grid w-full max-w-[1280px] overflow-hidden rounded-2xl border border-line bg-sheet shadow-xl md:min-h-[calc(100dvh-2.5rem)] md:grid-cols-[0.92fr_1.08fr] md:rounded-[28px]">
      <aside class="relative hidden min-h-full overflow-hidden bg-sidebar md:block">
        <img :src="loginSplash" alt="Maskot SOKIN WARTIN di kedai kopi" class="absolute inset-0 h-full w-full object-cover object-center" />
        <div class="absolute inset-0 bg-black/10" aria-hidden="true"></div>
      </aside>

      <section class="flex min-w-0 flex-col bg-sheet px-5 py-4 sm:px-10 sm:py-6 md:px-14 md:py-8 lg:px-20">
        <header class="flex items-center justify-between gap-4">
          <img :src="logo" alt="SOKIN WARTIN" class="h-auto w-32 md:hidden" />
          <span class="hidden md:block"></span>
          <button type="button" class="dt-icon-btn" :aria-label="theme === 'dark' ? 'Gunakan tema terang' : 'Gunakan tema gelap'" @click="toggleTheme">
            <span class="material-symbols-outlined text-[20px]">{{ theme === 'dark' ? 'light_mode' : 'dark_mode' }}</span>
          </button>
        </header>

        <div class="mx-auto flex w-full max-w-[420px] flex-1 flex-col justify-center py-8 md:py-12">
          <div>
            <p class="text-[12px] font-semibold text-leaf">Terminal kasir</p>
            <h1 class="mt-2 font-display text-[28px] font-extrabold leading-tight tracking-[-0.03em] text-ink">Masuk ke akun</h1>
            <p class="mt-2 text-[13px] leading-relaxed text-muted">Gunakan akun operasional untuk membuka WARTIN POS.</p>
          </div>

          <div role="group" aria-label="Pilih peran" class="mt-7 grid grid-cols-2 gap-2">
            <button
              v-for="card in roleCards"
              :key="card.role"
              type="button"
              class="flex min-h-11 items-center justify-center gap-1.5 rounded-lg border px-2 text-[11px] font-bold transition-colors"
              :class="selectedRole === card.role ? 'border-leaf bg-leaf-soft text-leaf' : 'border-line bg-sheet text-muted'"
              :aria-pressed="selectedRole === card.role"
              @click="selectRole(card.role)"
            >
              <span class="material-symbols-outlined text-[17px]">{{ card.icon }}</span>
              <span class="truncate">{{ card.label }}</span>
            </button>
          </div>

          <form class="mt-6 space-y-4" @submit.prevent="submit">
            <label class="block">
              <span class="mb-1.5 block text-[12px] font-semibold text-ink">Username</span>
              <input
                id="username-mobile"
                v-model="username"
                type="text"
                autocomplete="username"
                placeholder="Masukkan username"
                class="h-12 w-full rounded-lg border border-line bg-sheet px-3 text-[14px] text-ink placeholder:text-muted focus:border-leaf focus:outline-none"
              />
            </label>

            <label class="block">
              <span class="mb-1.5 block text-[12px] font-semibold text-ink">Password</span>
              <span class="relative flex items-center">
                <input
                  id="password-mobile"
                  v-model="password"
                  :type="showPass ? 'text' : 'password'"
                  autocomplete="current-password"
                  placeholder="Masukkan kata sandi"
                  class="h-12 w-full rounded-lg border bg-sheet px-3 pr-12 text-[14px] text-ink placeholder:text-muted focus:outline-none"
                  :class="error ? 'border-chili' : 'border-line focus:border-leaf'"
                />
                <button type="button" class="absolute right-0 flex h-12 w-12 items-center justify-center text-muted" aria-label="Tampilkan atau sembunyikan kata sandi" @click="showPass = !showPass">
                  <span class="material-symbols-outlined text-[20px]">{{ showPass ? 'visibility_off' : 'visibility' }}</span>
                </button>
              </span>
            </label>

            <p v-if="error" class="rounded-lg border border-chili/20 bg-chili-soft px-3 py-2.5 text-[12px] font-semibold text-chili" role="alert">{{ error }}</p>

            <div class="flex items-center justify-between gap-3">
              <label class="flex min-h-11 cursor-pointer items-center gap-2">
                <input v-model="remember" type="checkbox" class="h-4 w-4 accent-leaf" />
                <span class="text-[12px] text-muted">Ingat perangkat ini</span>
              </label>
              <button type="button" class="min-h-11 px-1 text-[12px] font-bold text-leaf" @click="navigate('lupa-password')">Lupa password?</button>
            </div>

            <button type="submit" class="dt-primary-btn h-12 w-full rounded-lg text-[14px]">Masuk ke WARTIN POS</button>
          </form>

          <p class="mt-7 border-t border-line pt-4 text-[11px] leading-relaxed text-muted">Akun demo memakai password <span class="font-bold text-ink">wartin123</span>. {{ backendOnline ? 'Ganti setelah masuk.' : 'Mode lokal hanya untuk demo. Kelola akun dan ganti password memerlukan server toko.' }}</p>
        </div>

        <p class="text-center text-[11px] text-muted md:text-left">© 2026 {{ store.name }}, {{ store.address }}</p>
      </section>
    </div>
  </main>
</template>
