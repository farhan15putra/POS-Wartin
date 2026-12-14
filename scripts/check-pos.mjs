import assert from 'node:assert/strict'
import { basePrice, dateKey, isPromoActive, nextTransactionNumber, orderTotals, productAvailable, receiptSummary } from '../src/lib/pos-rules.js'
import { ROLE_ACCESS, ROLE_DEFAULT_ROUTE, ROLE_LABELS } from '../src/lib/roles.js'

assert.equal(ROLE_LABELS.owner, 'Owner')
assert.equal(ROLE_LABELS.admin, 'Admin')
assert.equal(ROLE_DEFAULT_ROUTE.owner, 'dashboard')
assert.ok(ROLE_ACCESS.owner.includes('dashboard'))
assert.ok(ROLE_ACCESS.admin.every((route) => ROLE_ACCESS.owner.includes(route)))
assert.ok(!ROLE_ACCESS.admin.includes('dashboard'))

const expired = { active: true, period: '01 Nov - 30 Nov 2026', scope: 'Semua Menu', type: 'percent', value: 15 }
assert.equal(isPromoActive(expired, new Date('2026-12-12T05:00:00Z')), true)
assert.equal(isPromoActive(expired, new Date('2026-11-30T16:59:59Z')), true)
assert.equal(isPromoActive(expired, new Date('2026-11-30T17:00:00Z')), true)
assert.equal(isPromoActive(expired, new Date('2026-10-31T16:59:59Z')), true)
assert.equal(isPromoActive({ ...expired, active: false }), false)
assert.equal(isPromoActive({ active: true, startDate: '2027-01-01' }, new Date('2026-12-12')), true)
assert.equal(dateKey('05 Nov 2026'), '2026-11-05')
assert.equal(dateKey('12 Des 2026'), '2026-12-12')
assert.equal(nextTransactionNumber([{ id: 'TRX-0042' }, { id: 'TRX-0035' }]), 43)
assert.equal(nextTransactionNumber([{ id: 'TRX-0043-uuid' }]), 44)

const coffee = { id: 6, name: 'Kopi', category: 'minuman', price: 18000, promoPercent: 15, qty: 1, extra: 0 }
const promo = { ...expired, period: 'Sepanjang waktu' }
assert.equal(basePrice(coffee), 15300)
assert.equal(basePrice({ price: 18000, promo: 15 }), 15300)
assert.equal(orderTotals([coffee], promo).total, 15300)
assert.equal(orderTotals([coffee], { ...promo, value: 20 }).total, 14400)
assert.equal(orderTotals([coffee], expired, new Date('2026-12-12')).promoDiscount, 0)
assert.equal(orderTotals([coffee], { ...promo, scope: 'makanan' }).promoDiscount, 0)
assert.equal(orderTotals([{ ...coffee, extra: 5000 }], promo).total, 20300)
assert.equal(orderTotals([coffee], { ...promo, type: 'amount', value: 5000 }).total, 13000)
assert.equal(orderTotals([coffee], { ...promo, min: 30000 }).promoDiscount, 0)
assert.equal(orderTotals([coffee], { ...promo, value: 1000 }).total, 0)
assert.equal(productAvailable({ sku: 'MNM-001', stock: 25 }, [{ code: 'BHK-019', stock: 0 }]), false)
assert.equal(productAvailable({ sku: 'MNM-001', stock: 25 }, [{ code: 'BHK-019', stock: 1 }]), true)
assert.equal(productAvailable({ ingredientCodes: ['missing'] }, []), false)
assert.equal(productAvailable({ available: false, stock: 25 }, []), false)
assert.equal(productAvailable(undefined, []), false)
assert.equal(receiptSummary({ id: 'TRX-0042', total: 86000 }).summaryOnly, true)
assert.deepEqual(receiptSummary({ id: 'TRX-0042', total: 86000 }).items, [])

const storage = new Map()
globalThis.localStorage = { getItem: (key) => storage.get(key) ?? null, setItem: (key, value) => storage.set(key, value) }
const { readLocalData, saveLocalData } = await import('../src/lib/local-data.js')
saveLocalData({ receipts: { 'TRX-0043': { total: 15300 } } })
saveLocalData({ settings: { store_name: 'Test' } })
assert.equal(readLocalData().receipts['TRX-0043'].total, 15300)
storage.set('wartin-pos-data', 'bad JSON')
assert.deepEqual(readLocalData(), {})
localStorage.setItem = () => { throw new Error('QuotaExceededError') }
assert.throws(() => saveLocalData({ transactions: [] }), /QuotaExceededError/)
console.log('POS regression checks passed: promo dates, non-stacking discounts, original price, unique sequence, stock gating, receipt summaries, durable local storage.')
