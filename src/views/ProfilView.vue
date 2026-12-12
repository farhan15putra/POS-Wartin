<script setup>
import { computed, reactive, ref } from 'vue'
import { api, backendOnline } from '../lib/api'
import { logout, showToast, user } from '../lib/store'
import { ROLE_INFO, ROLE_LABELS } from '../lib/roles'

const info = computed(() => ROLE_INFO[user.value?.role] || { access: [] })
const roleLabel = computed(() => ROLE_LABELS[user.value?.role] || user.value?.role || '-')
const form = reactive({ current: '', next: '', confirm: '' })
const error = ref('')
const saving = ref(false)

async function save() {
  error.value = ''
  if (form.next.length < 8) {
    error.value = 'Kata sandi baru minimal 8 karakter.'
    return
  }
  if (form.next !== form.confirm) {
    error.value = 'Konfirmasi kata sandi tidak cocok.'
    return
  }
  if (!backendOnline.value) {
    error.value = 'Ganti password memerlukan koneksi ke server toko.'
    return
  }
  saving.value = true
  try {
    await api.changePassword(form.current, form.next)
    showToast('Kata sandi diperbarui. Silakan masuk lagi.')
    logout()
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="px-3 pt-3 md:px-6 md:pt-6">
    <header>
      <h1 class="text-[20px] font-bold leading-tight tracking-tight text-ink md:text-headline-xl">Profil saya</h1>
      <p class="mt-0.5 text-[12px] text-muted md:text-body-md">Identitas akun dan kata sandi.</p>
    </header>

    <section class="dt-card mt-3 p-3 md:p-6">
      <div class="flex items-center gap-3">
        <span class="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-leaf-soft text-[16px] font-extrabold text-leaf">{{ user?.initials }}</span>
        <span class="min-w-0">
          <span class="block truncate text-[16px] font-bold text-ink">{{ user?.name }}</span>
          <span class="block text-[12px] text-muted">{{ roleLabel }}, {{ user?.terminal }}</span>
        </span>
      </div>
      <div class="mt-4 border-t border-line pt-3">
        <p class="text-[12px] font-semibold text-ink">Akses yang tersedia</p>
        <div class="mt-2 flex flex-wrap gap-1.5">
          <span v-for="access in info.access" :key="access" class="rounded-full bg-paper px-2.5 py-1 text-[11px] font-semibold text-muted">{{ access }}</span>
        </div>
      </div>
    </section>

    <form class="dt-card mt-3 p-3 md:p-6" @submit.prevent="save">
      <h2 class="text-[14px] font-bold text-ink">Ganti kata sandi</h2>
      <p class="mt-0.5 text-[11px] text-muted">Setelah berhasil, sesi ini berakhir dan Anda diminta masuk lagi.</p>
      <label class="mt-3 block">
        <span class="mb-1 block text-[12px] font-semibold text-ink">Kata sandi saat ini</span>
        <input v-model="form.current" type="password" autocomplete="current-password" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
      </label>
      <label class="mt-3 block">
        <span class="mb-1 block text-[12px] font-semibold text-ink">Kata sandi baru</span>
        <input v-model="form.next" type="password" autocomplete="new-password" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
      </label>
      <label class="mt-3 block">
        <span class="mb-1 block text-[12px] font-semibold text-ink">Konfirmasi kata sandi baru</span>
        <input v-model="form.confirm" type="password" autocomplete="new-password" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
      </label>
      <p v-if="error" class="mt-3 rounded-xl bg-chili-soft px-3 py-2 text-[12px] font-semibold text-chili" role="alert">{{ error }}</p>
      <p v-if="!backendOnline" class="mt-3 rounded-xl bg-saffron-soft px-3 py-2 text-[12px] text-ink">Ganti password tersedia saat terhubung ke server toko. Mode lokal memakai akun demo; hubungi admin untuk akun operasional.</p>
      <button type="submit" class="dt-primary-btn mt-4 w-full md:w-auto md:px-6" :disabled="saving || !backendOnline">
        <span class="material-symbols-outlined text-[20px]">lock</span>{{ saving ? 'Menyimpan...' : 'Simpan kata sandi' }}
      </button>
    </form>
  </div>
</template>
