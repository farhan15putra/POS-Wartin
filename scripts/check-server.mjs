import assert from 'node:assert/strict'
import fs from 'node:fs'
import os from 'node:os'
import path from 'node:path'

const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'wartin-check-'))
process.env.WARTIN_DATA_DIR = dir
const { openDb } = await import('../server/db.js')
let db = await openDb()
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
  const { one, all, run } = await import('../server/db.js')
  assert.equal(one('SELECT COUNT(*) AS n FROM transactions').n, 11)
  assert.equal((await request('/finance')).response.status, 403)
  assert.equal((await request('/users', 'POST', { username: 'bad-owner', name: 'Owner', role: 'owner', password: 'Password123' })).response.status, 403)
  assert.equal((await request('/users', 'POST', { username: 'bad-role', name: 'Role', role: 'toString', password: 'Password123' })).response.status, 400)
  const ownerId = one("SELECT id FROM users WHERE role = 'owner'").id
  assert.equal((await request(`/users/${ownerId}`, 'POST', { password: 'Password123' })).response.status, 403)
  assert.equal((await request(`/users/${ownerId}`, 'POST', { role: 'kasir' })).response.status, 403)
  assert.equal((await request(`/users/${ownerId}/toggle`, 'POST')).response.status, 403)
  const employee = await request('/users', 'POST', { username: 'employee', name: 'Karyawan', role: 'kasir', password: 'Password123' })
  assert.equal(employee.response.status, 201)
  const employeeId = employee.data.users.find((u) => u.username === 'employee').id
  assert.equal((await request(`/users/${employeeId}`, 'POST', { role: 'staf-gudang' })).response.status, 200)
  assert.equal((await request(`/users/${employeeId}/toggle`, 'POST')).response.status, 200)
  const ownerLogin = await request('/login', 'POST', { username: 'owner', password: 'wartin123' })
  assert.equal(ownerLogin.data.user.role, 'owner')
  cookie = ownerLogin.response.headers.get('set-cookie').split(';')[0]
  assert.equal((await request(`/users/${ownerId}/toggle`, 'POST')).response.status, 400)
  assert.equal((await request(`/users/${ownerId}`, 'POST', { role: 'admin' })).response.status, 400)
  assert.equal((await request('/settings', 'PUT', { settings: { store_name: 'Owner Store' } })).response.status, 200)
  assert.equal((await request('/collection/categories', 'PUT', { items: (await request('/bootstrap')).data.categories })).response.status, 200)
  assert.equal((await request('/users')).response.status, 200)
  assert.equal((await request('/summary')).response.status, 200)
  assert.equal((await request(`/transactions/${first.data.id}/receipt`)).response.status, 200)
  const finance = await request('/finance')
  assert.equal(finance.response.status, 200)
  assert.equal(finance.data.today.revenue, 45900)
  assert.equal(finance.data.today.paidCount, 3)
  assert.equal(finance.data.today.balance, 45900)
  assert.equal(finance.data.history.find((row) => row.date === '2026-11-05').revenue, 596000)
  for (const username of ['kasir', 'staf-gudang']) {
    const session = await request('/login', 'POST', { username, password: 'wartin123' })
    cookie = session.response.headers.get('set-cookie').split(';')[0]
    assert.equal((await request('/finance')).response.status, 403)
    assert.equal((await request('/users')).response.status, 403)
  }
  const adminLogin = await request('/login', 'POST', { username: 'admin', password: 'wartin123' })
  cookie = adminLogin.response.headers.get('set-cookie').split(';')[0]
  assert.equal((await request('/change-password', 'POST', { current: 'wartin123', next: 'Regression123!' })).response.status, 200)
  assert.equal((await request('/login', 'POST', { username: 'admin', password: 'Regression123!' })).response.status, 200)
  const { financeSummary } = await import('../server/finance.js')
  const sample = financeSummary([
    { date: '01 Jan 2027', total: 100, status: 'Lunas' },
    { date: '01 Jan 2027', total: 80, status: 'Belum Lunas' },
    { date: '01 Jan 2027', total: 50, status: 'Dibatalkan' },
  ], [
    { date: '2027-01-01', total: 150, status: 'Diterima' },
    { date: '01 Jan 2027', total: 900, status: 'Menunggu' },
  ], new Date('2026-12-31T17:01:00Z'))
  assert.deepEqual(sample.today, { date: '2027-01-01', revenue: 100, purchases: 150, paidCount: 1, unpaid: 80, cancelledCount: 1, balance: -50 })
  assert.equal(financeSummary([], [], new Date('2026-12-31T17:01:00Z')).today.revenue, 0)
  run("DELETE FROM users WHERE role = 'owner'")
  run("DELETE FROM meta WHERE key = 'separate_owner_role'")
  run("UPDATE users SET role_label = 'Admin/Owner' WHERE username = 'admin'")
  const passwordHash = one("SELECT password_hash FROM users WHERE username = 'admin'").password_hash
  db.close()
  db = await openDb()
  const migratedOwner = one("SELECT * FROM users WHERE username = 'admin'")
  assert.equal(migratedOwner.role, 'owner')
  assert.equal(migratedOwner.password_hash, passwordHash)
  run("INSERT INTO users (username,name,role,role_label,initials,terminal,salt,password_hash,active,created_at) SELECT 'admin2',name,'admin','Admin',initials,terminal,salt,password_hash,1,created_at FROM users WHERE username = 'admin'")
  db.close()
  db = await openDb()
  assert.equal(all("SELECT id FROM users WHERE role = 'owner'").length, 1)
  assert.equal(one("SELECT role FROM users WHERE username = 'admin2'").role, 'admin')
  console.log('Server checks passed: existing POS checks, owner/admin permissions, employee management, last-owner guard, finance totals, WIB rollover, empty history, legacy migration and idempotence.')
} finally {
  await new Promise((resolve) => server.close(resolve))
  db.close()
  fs.rmSync(dir, { recursive: true, force: true })
}
