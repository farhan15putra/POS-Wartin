<script setup>
import { reactive, ref, watch } from 'vue'
import { api, backendOnline } from '../lib/api'
import { hydrate, store } from '../mocks/data'
import { saveLocalData } from '../lib/local-data'
import { showToast } from '../lib/store'

const form = reactive({
  store_name: store.name,
  store_badge: store.badge,
  store_tagline: store.tagline,
  store_address: store.address,
  store_phone: store.phone,
  store_footer: store.footerNote,
})
const error = ref('')
const saving = ref(false)

watch(() => store.name, (name) => {
  if (name) form.store_name = name
})
watch(() => store.footerNote, (note) => {
  if (note) form.store_footer = note
})

const fields = [
  { key: 'store_name', label: 'Nama toko' },
  { key: 'store_badge', label: 'Badge' },
  { key: 'store_tagline', label: 'Tagline' },
  { key: 'store_address', label: 'Alamat' },
  { key: 'store_phone', label: 'Telepon' },
  { key: 'store_footer', label: 'Footer struk' },
]

async function save() {
  error.value = ''
  saving.value = true
  try {
    if (backendOnline.value) await api.saveSettings(form)
    saveLocalData({ settings: { ...form } })
    hydrate({ settings: form })
    showToast('Pengaturan toko disimpan')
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
      <h1 class="text-[20px] font-bold leading-tight tracking-tight text-ink md:text-headline-xl">Pengaturan toko</h1>
      <p class="mt-0.5 text-[12px] text-muted md:text-body-md">Identitas toko yang tampil di kasir, login, dan struk.</p>
    </header>

    <form class="dt-card mt-3 p-3 md:p-6" @submit.prevent="save">
      <label v-for="field in fields" :key="field.key" class="mb-3 block last:mb-0">
        <span class="mb-1 block text-[12px] font-semibold text-ink">{{ field.label }}</span>
        <input v-model="form[field.key]" type="text" class="h-12 w-full rounded-xl border border-line bg-paper px-3 text-[14px] text-ink focus:outline-none" />
      </label>

      <p v-if="!backendOnline" class="mb-3 rounded-xl bg-saffron-soft px-3 py-2 text-[12px] text-ink">Mode lokal: pengaturan disimpan hanya pada perangkat dan browser ini.</p>
      <p v-if="error" class="mb-3 rounded-xl bg-chili-soft px-3 py-2 text-[12px] font-semibold text-chili" role="alert">{{ error }}</p>

      <button type="submit" class="dt-primary-btn w-full md:w-auto md:px-6" :disabled="saving">
        <span class="material-symbols-outlined text-[20px]">save</span>{{ saving ? 'Menyimpan...' : 'Simpan pengaturan' }}
      </button>
    </form>

    <section class="dt-card mt-3 p-3 md:p-6">
      <h2 class="text-[13px] font-bold text-ink">Pratinjau struk</h2>
      <p class="mt-1 font-mono text-[11px] text-muted">*** {{ form.store_name }} {{ form.store_badge }} ***</p>
      <p class="font-mono text-[11px] text-muted">{{ form.store_address }}</p>
      <p class="font-mono text-[11px] text-muted">Telp: {{ form.store_phone }}</p>
      <p class="mt-1 font-mono text-[11px] text-muted">{{ form.store_footer }}</p>
    </section>
  </div>
</template>
