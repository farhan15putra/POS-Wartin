<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api, backendOnline } from '../lib/api'
import { ROLE_INFO, ROLE_LABELS } from '../lib/roles'
import { showToast, user as currentUser } from '../lib/store'

const users = ref([])
const loading = ref(false)
const error = ref('')
const drawer = ref(false)
const editing = ref(null)
const draft = reactive({ username: '', name: '', role: 'kasir', password: '', active: true })
const roles = computed(() => Object.entries(ROLE_LABELS)
  .filter(([id]) => id !== 'owner' || currentUser.value?.role === 'owner')
  .map(([id, label]) => ({ id, label, icon: ROLE_INFO[id].icon, description: ROLE_INFO[id].description })))
const canManage = (account) => account.role !== 'owner' || currentUser.value?.role === 'owner'

const activeCount = computed(() => users.value.filter((user) => user.active).length)

async function load() {
  if (!backendOnline.value) return
  loading.value = true
  error.value = ''
  try {
    const result = await api.listUsers()
    users.value = result.users
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

onMounted(load)

function open(user = null) {
  editing.value = user
  Object.assign(draft, user
    ? { username: user.username, name: user.name, role: user.role, password: '', active: user.active }
    : { username: '', name: '', role: 'kasir', password: '', active: true })
  error.value = ''
  drawer.value = true
}

async function save() {
  error.value = ''
  const payload = {
    name: draft.name.trim(),
    role: draft.role,
    active: draft.active,
  }
  if (!editing.value) payload.username = draft.username.trim()
  if (draft.password) payload.password = draft.password
  try {
    if (editing.value) await api.updateUser(editing.value.id, payload)
    else await api.createUser(payload)
    showToast(editing.value ? 'Akun diperbarui' : 'Akun ditambahkan')
    drawer.value = false
    await load()
  } catch (e) {
    error.value = e.message
  }
}

async function toggle(user) {
  error.value = ''
  try {
    await api.toggleUser(user.id)
    showToast(`${user.name} ${user.active ? 'dinonaktifkan' : 'diaktifkan'}`)
    await load()
  } catch (e) {
    error.value = e.message
    showToast(e.message)
  }
}
</script>

<template>
  <div class="px-3 pt-3 md:px-6 md:pt-6">
    <header class="flex items-start gap-2">
      <div class="min-w-0 flex-1">
        <h1 class="text-[20px] font-bold leading-tight tracking-tight text-ink md:text-headline-xl">Kelola akun</h1>
        <p class="mt-0.5 text-[12px] text-muted md:text-body-md">Atur pengguna, peran, dan kata sandi mereka.</p>
        <p class="mt-1 text-[11px] font-semibold text-leaf">{{ activeCount }} akun aktif dari {{ users.length }} akun</p>
      </div>
      <button v-if="backendOnline" type="button" class="dt-primary-btn shrink-0 px-3 md:px-5" @click="open()">
        <span class="material-symbols-outlined text-[20px]">person_add</span>Tambah
      </button>
    </header>

    <p v-if="error" class="mt-3 rounded-xl border border-chili/20 bg-chili-soft px-3 py-2 text-[12px] font-semibold text-chili" role="alert">{{ error }}</p>

    <div v-if="!backendOnline" class="dt-card mt-3 px-4 py-10 text-center">
      <span class="material-symbols-outlined text-[36px] text-saffron">cloud_off</span>
      <p class="mt-2 text-[14px] font-bold text-ink">Kelola akun memerlukan server toko</p>
      <p class="mt-1 text-[12px] text-muted">Mode lokal tidak dapat mengubah akun. Buka aplikasi yang terhubung ke server toko atau hubungi admin.</p>
    </div>

    <p v-else-if="loading" class="mt-3 space-y-2">
      <span v-for="n in 3" :key="n" class="dt-skeleton block h-20 w-full"></span>
    </p>

    <p v-else-if="!users.length" class="dt-card mt-3 px-4 py-10 text-center text-[13px] text-muted">Belum ada akun.</p>

    <ul v-else class="dt-card mt-3 divide-y divide-line overflow-hidden">
      <li v-for="user in users" :key="user.id" class="px-3 py-2.5">
        <div class="flex items-start gap-2.5">
          <span class="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-leaf-soft text-[13px] font-extrabold text-leaf">{{ user.initials }}</span>
          <span class="min-w-0 flex-1">
            <span class="block truncate text-[14px] font-bold text-ink">{{ user.name }}</span>
            <span class="block truncate text-[11px] text-muted">{{ user.username }}</span>
          </span>
          <span class="shrink-0 rounded-lg px-2 py-1 text-[10px] font-bold" :class="user.active ? 'bg-leaf-soft text-leaf' : 'bg-chili-soft text-chili'">{{ user.active ? 'Aktif' : 'Nonaktif' }}</span>
        </div>
        <div class="mt-2 flex items-center justify-between gap-2 border-t border-dashed border-line pt-2">
          <span class="text-[12px] font-semibold text-ink">{{ ROLE_LABELS[user.role] || user.role }}</span>
          <span v-if="canManage(user)" class="flex items-center gap-1">
            <button type="button" class="dt-icon-btn" :aria-label="`Ubah ${user.name}`" @click="open(user)"><span class="material-symbols-outlined text-[19px]">edit</span></button>
            <button type="button" class="min-h-[44px] rounded-xl px-2.5 text-[11px] font-bold" :class="user.active ? 'bg-chili-soft text-chili' : 'bg-leaf-soft text-leaf'" @click="toggle(user)">{{ user.active ? 'Nonaktifkan' : 'Aktifkan' }}</button>
          </span>
          <span v-else class="text-[12px] text-muted">Dikelola owner</span>
        </div>
      </li>
    </ul>

    <div v-if="drawer" class="dt-sheet z-[60] md:items-center md:p-4" @click.self="drawer = false">
      <section class="dt-sheet-panel md:max-w-md md:rounded-2xl" role="dialog" aria-modal="true" aria-label="Form akun">
        <div class="dt-handle md:hidden"></div>
        <header class="flex items-center justify-between border-b border-line px-3 pb-3 pt-1 md:border-surface-container-high md:px-6 md:pb-5 md:pt-5">
          <div>
            <h2 class="text-[16px] font-bold tracking-tight text-ink">{{ editing ? 'Ubah akun' : 'Tambah akun' }}</h2>
            <p class="text-[12px] text-muted">Tentukan peran dan hak aksesnya.</p>
          </div>
          <button type="button" class="dt-icon-btn" aria-label="Tutup" @click="drawer = false"><span class="material-symbols-outlined">close</span></button>
        </header>

        <form class="min-h-0 flex-1 space-y-3 overflow-y-auto px-3 py-4 scrollbar-none md:px-6" @submit.prevent="save">
          <label v-if="!editing" class="block">
            <span class="mb-1 block text-[12px] font-semibold text-ink">Username</span>
            <input v-model="draft.username" type="text" autocomplete="off" placeholder="mis. kasir2" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
          </label>
          <label class="block">
            <span class="mb-1 block text-[12px] font-semibold text-ink">Nama</span>
            <input v-model="draft.name" type="text" placeholder="Nama lengkap" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
          </label>
          <div>
            <span class="mb-1 block text-[12px] font-semibold text-ink">Peran</span>
            <div class="grid grid-cols-1 gap-2 sm:grid-cols-2">
              <button v-for="role in roles" :key="role.id" type="button" class="flex min-h-[48px] items-center gap-2 rounded-xl border px-3 text-left" :class="draft.role === role.id ? 'border-leaf bg-leaf-soft text-ink' : 'border-line bg-sheet text-muted'" @click="draft.role = role.id">
                <span class="material-symbols-outlined text-[19px]" :class="draft.role === role.id ? 'text-leaf' : ''">{{ role.icon }}</span>
                <span class="text-[12px] font-bold">{{ role.label }}</span>
              </button>
            </div>
            <p class="mt-1.5 text-[11px] text-muted">{{ ROLE_INFO[draft.role].description }}</p>
          </div>
          <label class="block">
            <span class="mb-1 block text-[12px] font-semibold text-ink">{{ editing ? 'Kata sandi baru (kosongkan bila tidak diubah)' : 'Kata sandi' }}</span>
            <input v-model="draft.password" type="password" autocomplete="new-password" placeholder="Minimal 8 karakter" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
          </label>
          <p v-if="error" class="rounded-xl bg-chili-soft px-3 py-2 text-[12px] font-semibold text-chili" role="alert">{{ error }}</p>
        </form>

        <footer class="dt-safe-bottom flex gap-3 border-t border-line px-3 pt-3 md:border-surface-container-high md:px-6 md:pb-4">
          <button type="button" class="min-h-[48px] flex-1 rounded-xl border border-line px-4 text-[13px] font-semibold text-ink" @click="drawer = false">Batal</button>
          <button type="button" class="dt-primary-btn flex-1 md:rounded-xl" @click="save">Simpan akun</button>
        </footer>
      </section>
    </div>
  </div>
</template>
