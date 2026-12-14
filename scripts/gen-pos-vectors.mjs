// Generates backend/src/test/resources/pos-vectors.json by running the REAL
// src/lib/pos-rules.js against the REAL seeded rows, so the Java port is compared
// against the original module instead of hand-written expectations.
//
// Usage: node scripts/gen-pos-vectors.mjs
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')

// Seed a throwaway database so product/ingredient rows come from server/seed.js itself.
const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'wartin-vectors-'))
process.env.WARTIN_DATE_DIR_NOTE = 'unused'
process.env.WARTIN_DATA_DIR = dir
const { openDb, all } = await import('../server/db.js')
const db = await openDb()

const bool = (value) => value === true || value === 1 || value === '1'
// Exactly the mapping collections.products.read() / collections.ingredients.read() use in app.js.
const products = all('SELECT * FROM products ORDER BY sort_order, id').map((r) => ({
  id: r.id, sku: r.sku, name: r.name, category: r.category, price: r.price,
  promo: r.promo_percent, promoPercent: r.promo_percent, available: bool(r.available),
  stock: r.stock, image: r.image, groups: JSON.parse(r.groups_json || '[]'),
}))
const ingredients = all('SELECT * FROM ingredients ORDER BY sort_order, id').map((r) => ({
  id: r.id, code: r.code, name: r.name, category: r.category, unit: r.unit, stock: r.stock,
  min: r.min_stock, status: r.status, updated: r.updated, updatedTime: r.updated_time,
}))

const {
  basePrice, dateKey, isPromoActive, lineTotal, lineUnit,
  nextTransactionNumber, orderTotals, productAvailable, receiptSummary,
} = await import('../src/lib/pos-rules.js')

const findBySku = (sku) => {
  const found = products.find((item) => item.sku === sku)
  if (!found) throw new Error(`missing product ${sku}`)
  return found
}
const line = (sku, qty, extra = 0) => ({ ...findBySku(sku), qty, extra })

const promos = {
  none: null,
  promo15Coffee: { id: 1, code: 'PROMO15', name: 'Promo Kopi Sore', type: 'percent', value: 15, scope: 'Kopi Susu Gula Aren', min: 0, active: true },
  hemat5k: { id: 2, code: 'HEMAT5K', name: 'Potongan Rp 5.000', type: 'amount', value: 5000, scope: 'Semua Menu', min: 30000, active: true },
  paketDuoMinuman: { id: 3, code: 'PAKETDUO', name: 'Paket Duo Minuman', type: 'percent', value: 20, scope: 'Minuman', min: 0, active: false },
  allMenuPercent20: { id: 9, code: 'ALL20', name: 'All 20', type: 'percent', value: 20, scope: 'Semua Menu', min: 0, active: true },
  allMenuPercent100: { id: 10, code: 'ALL100', name: 'All 100', type: 'percent', value: 100, scope: 'Semua Menu', min: 0, active: true },
  allMenuAmount1000: { id: 11, code: 'ALL1K', name: 'All 1000', type: 'amount', value: 1000, scope: 'Semua Menu', min: 0, active: true },
  makananPercent10: { id: 12, code: 'MKN10', name: 'Makanan 10', type: 'percent', value: 10, scope: 'makanan', min: 0, active: true },
  minMin100k: { id: 13, code: 'MIN100K', name: 'Min 100k', type: 'percent', value: 10, scope: 'Semua Menu', min: 100000, active: true },
  amountOverGross: { id: 14, code: 'OVER', name: 'Over', type: 'amount', value: 999999, scope: 'Semua Menu', min: 0, active: true },
  negativeValue: { id: 15, code: 'NEG', name: 'Neg', type: 'percent', value: -10, scope: 'Semua Menu', min: 0, active: true },
  aboveHundredValue: { id: 16, code: 'BIGH', name: 'Big', type: 'percent', value: 250, scope: 'Semua Menu', min: 0, active: true },
  unknownScope: { id: 17, code: 'NONE', name: 'None', type: 'percent', value: 50, scope: 'Tidak Ada', min: 0, active: true },
}

const orders = {
  empty: [],
  singleCoffee: [line('KOP-001', 1)],
  singleCoffeeWithExtra: [line('KOP-001', 1, 5000)],
  twoCoffee: [line('KOP-001', 2)],
  mixedOrder: [line('KOP-001', 2), line('MKN-001', 1, 4000), line('MNM-002', 3), line('CML-002', 1)],
  foodOnly: [line('MKN-001', 1), line('MKN-002', 2)],
  drinkOnly: [line('MNM-001', 2), line('MNM-003', 1, 5000)],
  fractionalPrice: [{ id: 99, sku: 'X', name: 'Fractional', category: 'makanan', price: 1000.5, promoPercent: 0, qty: 1, extra: 0 }],
  roundingHalf: [{ id: 98, sku: 'X2', name: 'Rounding', category: 'makanan', price: 3333.5, promoPercent: 15, qty: 1, extra: 0 }],
  roundingDown: [{ id: 97, sku: 'X3', name: 'Rounding 2', category: 'makanan', price: 3334.6, promoPercent: 15, qty: 1, extra: 0 }],
  withMenuPromo: [line('KOP-001', 3), line('MNM-004', 2)],
  bigOrder: [line('MKN-001', 5, 9000), line('KOP-001', 4, 5000), line('MNM-003', 2), line('CML-001', 1, 6000)],
}

const orderTotalsVectors = []
for (const [orderName, lines] of Object.entries(orders)) {
  for (const [promoName, promo] of Object.entries(promos)) {
    orderTotalsVectors.push({
      order: orderName,
      promo: promoName,
      lines,
      expected: orderTotals(lines, promo),
      perLine: lines.map((l) => ({ basePrice: basePrice(l), lineUnit: lineUnit(l), lineTotal: lineTotal(l) })),
    })
  }
}

const basePriceCases = []
for (const product of products) {
  for (const qty of [1, 3]) {
    for (const extra of [0, 4000]) {
      const l = { ...product, qty, extra }
      basePriceCases.push({ line: l, basePrice: basePrice(l), lineUnit: lineUnit(l), lineTotal: lineTotal(l) })
    }
  }
}
// Promo percentages outside the normal range, plus null.
for (const promoPercent of [0, 1, 15, 33, 50, 99, 100, 150, -5, null]) {
  const l = { id: 500, sku: 'T', name: 'Test', category: 'makanan', price: 12345, promoPercent, qty: 2, extra: 0 }
  basePriceCases.push({ line: l, basePrice: basePrice(l), lineUnit: lineUnit(l), lineTotal: lineTotal(l) })
}
// Rounding edges: .5 must round half-up like Math.round, not half-even.
for (const price of [1000.5, 3333.5, 3334.6, 0.5, 1.5, 2.5, 18000]) {
  for (const promoPercent of [0, 15, 50]) {
    const l = { id: 600, sku: 'R', name: 'Round', category: 'makanan', price, promoPercent, qty: 1, extra: 0 }
    basePriceCases.push({ line: l, basePrice: basePrice(l), lineUnit: lineUnit(l), lineTotal: lineTotal(l) })
  }
}

const promoCases = Object.entries(promos).map(([name, promo]) => ({ name, promo, active: isPromoActive(promo) }))

const availabilityCases = []
for (const product of products) {
  availabilityCases.push({ product, ingredients, available: productAvailable(product, ingredients) })
}
const availabilityExtra = [
  [{ sku: 'MNM-001', stock: 25 }, [{ code: 'BHK-019', stock: 0 }]],
  [{ sku: 'MNM-001', stock: 25 }, [{ code: 'BHK-019', stock: 1 }]],
  [{ sku: 'MNM-002', stock: 5 }, [{ code: 'BHK-019', stock: 0 }]],
  [{ sku: 'MKN-001', stock: 5 }, [{ code: 'BHK-019', stock: 0 }]],
  [{ ingredientCodes: ['missing'], stock: 10 }, []],
  [{ ingredientCodes: ['BHK-001'], stock: 4 }, [{ code: 'BHK-001', stock: 0.2 }]],
  [{ ingredientCodes: ['BHK-001'], stock: 4 }, [{ code: 'BHK-001', stock: 0 }]],
  [{ available: false, stock: 25 }, []],
  [{ stock: 0 }, []],
  [{ stock: -1 }, []],
  [{ price: 1000 }, []],
  [{ stock: null }, []],
]
for (const [product, ing] of availabilityExtra) {
  availabilityCases.push({ product, ingredients: ing, available: productAvailable(product, ing) })
}

const sequenceCases = [
  [],
  [{ id: 'TRX-0042' }],
  [{ id: 'TRX-0042' }, { id: 'TRX-0035' }],
  [{ id: 'TRX-0043-uuid' }, { id: 'TRX-0002' }],
  [{ id: 'TRX-abc' }],
  [{ id: '' }],
  [{ id: 'TRX-9999' }, { id: 'TRX-10000' }],
  [{ id: 'TRX-0' }],
  [{ id: 'something' }, { id: 'TRX-0007-x-y' }],
  [{ id: 'TRX-0005-' }],
  [{ id: 'trx-0009' }],
].map((rows) => ({ ids: rows.map((r) => r.id), next: nextTransactionNumber(rows) }))

const dateKeyCases = [
  '2026-11-05', '05 Nov 2026', '12 Des 2026', '1 Jan 2027', '31 Agu 2026', '05 Nov 2026 ', ' 05 Nov 2026',
  '2026-1-5', '05 Nop 2026', '5 November 2026', '05 nov 2026', '05 NOV 2026', '', 'x', '05 Nov', '05 Nov 2026 extra',
  '29 Feb 2024', '00 Jan 2026', '5 Mei 2026',
].map((value) => ({ value, key: dateKey(value) }))

const receiptSummaryCases = [
  { id: 'TRX-0042', date: '05 Nov 2026', time: '14:22', customer: 'Meja 04', cashier: 'Siti Rahma', total: 86000, method: 'Tunai', status: 'Lunas' },
  { id: 'TRX-0000', total: 0 },
].map((row) => ({ row, expected: receiptSummary(row) }))

const vectors = {
  generatedBy: 'scripts/gen-pos-vectors.mjs',
  note: 'Expected values produced by the real src/lib/pos-rules.js.',
  basePriceCases,
  promoCases,
  orderTotalsVectors,
  availabilityCases,
  sequenceCases,
  dateKeyCases,
  receiptSummaryCases,
}

const out = path.join(root, 'backend/src/test/resources/pos-vectors.json')
fs.mkdirSync(path.dirname(out), { recursive: true })
fs.writeFileSync(out, `${JSON.stringify(vectors, null, 2)}\n`)
db.close()
fs.rmSync(dir, { recursive: true, force: true })
console.log(`Wrote ${out}`)
console.log(`  orderTotals: ${orderTotalsVectors.length}, basePrice: ${basePriceCases.length}, availability: ${availabilityCases.length}, sequence: ${sequenceCases.length}, dateKey: ${dateKeyCases.length}, receiptSummary: ${receiptSummaryCases.length}`)
