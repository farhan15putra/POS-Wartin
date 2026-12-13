import assert from 'node:assert/strict'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'wartin-check-'))
process.env.WARTIN_DATA_DIR = dir
const { openDb } = await import('../server/db.js')
const db = await openDb()
const { createServer } = await import('../server/app.js')
const server = createServer()
await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve))
const base = `http://127.0.0.1:${server.address().port}/api`
let cookie = ''
async function request(route, method = 'GET', data) {
  const response = await fetch(`${base}${route}`, {
    method, headers: { 'Content-Type': 'application/json', Cookie: cookie },
    body: data === undefined ? undefined : JSON.stringify(data),
  })
  return { response, data: await response.json() }
}

try {
  assert.equal((await request('/health')).response.status, 200)
  assert.equal((await request('/bootstrap')).response.status, 401)
  const login = await request('/login', 'POST', { username: 'admin', password: 'wartin123' })
  assert.equal(login.response.status, 200)
  cookie = login.response.headers.get('set-cookie').split(';')[0]
  assert.equal((await request('/transactions/TRX-0042/receipt')).data.receipt.code, '#TRX-0042')
  assert.equal((await request('/users')).response.status, 200)
  assert.equal((await request('/settings', 'PUT', { settings: { store_name: 'Regression Store' } })).response.status, 200)
  assert.equal((await request('/settings')).data.settings.store_name, 'Regression Store')
  const receipt = {
    items: [{ id: 6, name: 'Kopi Susu Gula Aren', qty: 1, extra: 0, unit: 15300, total: 15300 }],
    orderLabel: 'Take Away', cashier: 'Admin', subtotal: 18000, discount: 2700,
    total: 15300, method: 'cash', methodLabel: 'Tunai', cash: 20000,
  }
  const promoReceipt = await request('/transactions', 'POST', { ...receipt, promoCode: 'PROMO15' })
  assert.equal(promoReceipt.response.status, 201)
  assert.equal(promoReceipt.data.promoCode, 'PROMO15')
  assert.equal((await request('/transactions', 'POST', { ...receipt, items: [{ id: 7, qty: 1 }] })).response.status, 400)
  assert.equal((await request('/transactions', 'POST', { ...receipt, total: 1 })).response.status, 400)
  assert.equal((await request('/transactions', 'POST', { ...receipt, cash: 1 })).response.status, 400)
  assert.equal((await request('/transactions', 'POST', { ...receipt, items: [{ ...receipt.items[0], extra: 1 }] })).response.status, 400)
  assert.equal((await request('/transactions', 'POST', { ...receipt, items: [{ ...receipt.items[0], selections: { suhu: 'missing' } }] })).response.status, 400)
  const first = await request('/transactions', 'POST', receipt)
  const second = await request('/transactions', 'POST', receipt)
  assert.equal(first.response.status, 201)
  assert.equal(first.data.id, 'TRX-0044')
  assert.equal(second.data.id, 'TRX-0045')
  assert.equal((await request(`/transactions/${first.data.id}/receipt`)).data.receipt.change, 4700)
  const { one } = await import('../server/db.js')
  assert.equal(one('SELECT COUNT(*) AS n FROM transactions').n, 11)
  assert.equal((await request('/change-password', 'POST', { current: 'wartin123', next: 'Regression123!' })).response.status, 200)
  assert.equal((await request('/login', 'POST', { username: 'admin', password: 'Regression123!' })).response.status, 200)
  console.log('Server checks passed: auth, receipts, settings, users, password change, expired promo rejection, stock rejection, totals, sequential IDs.')
} finally {
  await new Promise((resolve) => server.close(resolve))
  db.close()
  fs.rmSync(dir, { recursive: true, force: true })
}
