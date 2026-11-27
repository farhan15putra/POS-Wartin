import { toRaw } from 'vue'
import { api, backendOnline } from './api'
import { hydrate } from '../mocks/data'

// Fire-and-forget writes: UI stays instant, failure never blocks the cashier.
export function syncCollection(name, items) {
  if (!backendOnline.value) return Promise.resolve(false)
  return api.saveCollection(name, toRaw(items))
    .then(() => true)
    .catch(() => false)
}

export function syncTransaction(receipt) {
  if (!backendOnline.value) return Promise.resolve(null)
  return api.saveTransaction(toRaw(receipt)).catch(() => null)
}

export function syncOpname(rows) {
  if (!backendOnline.value) return Promise.resolve(false)
  return api.saveOpname(toRaw(rows)).then(() => true).catch(() => false)
}

export function syncStatus(id, status) {
  if (!backendOnline.value) return Promise.resolve(false)
  return api.setTransactionStatus(id, status).then(() => true).catch(() => false)
}

export function syncAvailability(id, available) {
  if (!backendOnline.value) return Promise.resolve(false)
  return api.setAvailability(id, available).then(() => true).catch(() => false)
}

export async function loadRemoteData() {
  try {
    await api.health()
  } catch {
    backendOnline.value = false
    return null
  }
  backendOnline.value = true
  try {
    const data = await api.bootstrap()
    hydrate(data)
    return data
  } catch {
    // Server hidup tapi sesi belum ada / bukan admin: pakai data mock dulu.
    return null
  }
}
