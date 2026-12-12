import { toRaw } from 'vue'
import { api, backendOnline } from './api'
import { hydrate, products, transactions } from '../mocks/data'
import { readLocalData, saveLocalData } from './local-data'
import { nextTransactionNumber, receiptSummary } from './pos-rules'

// Fire-and-forget writes: UI stays instant, failure never blocks the cashier.
export function syncCollection(name, items) {
  try {
    saveLocalData({ [name]: toRaw(items) })
    hydrate({ [name]: items })
  } catch { return Promise.resolve(false) }
  if (!backendOnline.value) return Promise.resolve(false)
  return api.saveCollection(name, toRaw(items))
    .then(() => true)
    .catch(() => false)
}

export async function syncTransaction(receipt) {
  const data = readLocalData()
  const localId = crypto.randomUUID()
  const next = nextTransactionNumber([...transactions, ...(data.transactions || [])])
  // ponytail: ID lokal berakhiran UUID untuk perangkat terpisah; server memberi nomor urut saat online.
  let code = `#TRX-${String(next).padStart(4, '0')}-${localId}`
  if (backendOnline.value) {
    const saved = await api.saveTransaction(toRaw(receipt))
    code = saved.code
  }
  const stored = { ...toRaw(receipt), code }
  const row = {
    id: code.replace(/^#/, ''), date: stored.date, time: stored.time.replace(' WIB', ''),
    customer: stored.orderLabel, cashier: stored.cashier, method: stored.methodLabel,
    items: stored.items.reduce((sum, line) => sum + line.qty, 0), total: stored.total, status: 'Lunas',
  }
  const latest = readLocalData()
  const previous = new Map([...transactions, ...(latest.transactions || [])].map((t) => [t.id, t]))
  previous.delete(row.id)
  const rows = [row, ...previous.values()]
  try {
    saveLocalData({ transactions: rows, receipts: { ...latest.receipts, [row.id]: stored } })
  } catch {
    if (!backendOnline.value) throw new Error('Penyimpanan perangkat penuh atau tidak tersedia. Pesanan belum dihapus; kosongkan ruang lalu coba lagi.')
  }
  hydrate({ transactions: rows })
  return { code }
}

export async function loadReceipt(id) {
  const cached = readLocalData().receipts?.[id]
  if (cached) return { ...cached, status: transactions.find((t) => t.id === id)?.status }
  if (backendOnline.value) {
    try { return (await api.transactionReceipt(id)).receipt } catch { /* ringkasan lokal tetap tersedia */ }
  }
  const row = transactions.find((t) => t.id === id)
  if (!row) throw new Error('Transaksi tidak ditemukan')
  return receiptSummary(row)
}

export function syncOpname(rows) {
  if (!backendOnline.value) return Promise.resolve(false)
  return api.saveOpname(toRaw(rows)).then(() => true).catch(() => false)
}

export function syncStatus(id, status) {
  try { saveLocalData({ transactions: toRaw(transactions) }) } catch { return Promise.resolve(false) }
  if (!backendOnline.value) return Promise.resolve(false)
  return api.setTransactionStatus(id, status).then(() => true).catch(() => false)
}

export function syncAvailability(id, available) {
  try { saveLocalData({ products: toRaw(products) }) } catch { return Promise.resolve(false) }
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
    const local = readLocalData()
    const remoteIds = new Set((data.transactions || []).map((t) => t.id))
    data.transactions = [...(local.transactions || []).filter((t) => !remoteIds.has(t.id) && local.receipts?.[t.id]), ...(data.transactions || [])]
    hydrate(data)
    return data
  } catch {
    // Server hidup tapi sesi belum ada / bukan admin: pakai data mock dulu.
    return null
  }
}
