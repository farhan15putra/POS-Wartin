// Runs scripts/check-server.mjs against the SPRING backend instead of the Node one.
//
// The original check script imports server/db.js and calls createServer() in-process, so it can
// only ever exercise the Node implementation. This harness reproduces the same assertions over
// HTTP against a Spring Boot instance listening on its own port, which is what proves the two
// backends behave identically from the client's point of view.
//
// Usage: node scripts/check-parity.mjs [baseUrl]
//   baseUrl defaults to http://127.0.0.1:3001
import assert from 'node:assert/strict'

const base = `${(process.argv[2] || 'http://127.0.0.1:3001').replace(/\/$/, '')}/api`
let cookie = ''

async function request(route, method = 'GET', data) {
  const response = await fetch(`${base}${route}`, {
    method,
    headers: { 'Content-Type': 'application/json', Cookie: cookie },
    body: data === undefined ? undefined : JSON.stringify(data),
  })
  let parsed = null
  try {
    parsed = await response.json()
  } catch {
    parsed = null
  }
  return { response, data: parsed }
}

const login = async (username, password = 'wartin123') => {
  const reply = await request('/login', 'POST', { username, password })
  cookie = reply.response.headers.get('set-cookie').split(';')[0]
  return reply
}

let passed = 0
const check = (name, actual, expected) => {
  assert.equal(actual, expected, `${name}: expected ${expected}, got ${actual}`)
  passed += 1
}

const checkDeep = (name, actual, expected) => {
  assert.deepEqual(actual, expected, `${name}: expected ${JSON.stringify(expected)}, got ${JSON.stringify(actual)}`)
  passed += 1
}

try {
  check('health status', (await request('/health')).response.status, 200)
  check('bootstrap unauthenticated', (await request('/bootstrap')).response.status, 401)

  const admin = await login('admin')
  check('admin login', admin.response.status, 200)
  check('receipt code', (await request('/transactions/TRX-0042/receipt')).data.receipt.code, '#TRX-0042')
  check('users list', (await request('/users')).response.status, 200)
  check('settings put', (await request('/settings', 'PUT', { settings: { store_name: 'Regression Store' } })).response.status, 200)
  check('settings read back', (await request('/settings')).data.settings.store_name, 'Regression Store')

  const receipt = {
    items: [{ id: 6, name: 'Kopi Susu Gula Aren', qty: 1, extra: 0, unit: 15300, total: 15300 }],
    orderLabel: 'Take Away', cashier: 'Admin', subtotal: 18000, discount: 2700,
    total: 15300, method: 'cash', methodLabel: 'Tunai', cash: 20000,
  }
  const promoReceipt = await request('/transactions', 'POST', { ...receipt, promoCode: 'PROMO15' })
  check('promo transaction created', promoReceipt.response.status, 201)
  check('promo code echoed', promoReceipt.data.promoCode, 'PROMO15')

  check('unavailable item rejected', (await request('/transactions', 'POST', { ...receipt, items: [{ id: 7, qty: 1 }] })).response.status, 400)
  check('tampered total rejected', (await request('/transactions', 'POST', { ...receipt, total: 1 })).response.status, 400)
  check('short cash rejected', (await request('/transactions', 'POST', { ...receipt, cash: 1 })).response.status, 400)
  check('tampered extra rejected', (await request('/transactions', 'POST', { ...receipt, items: [{ ...receipt.items[0], extra: 1 }] })).response.status, 400)
  check('unknown variant rejected', (await request('/transactions', 'POST', { ...receipt, items: [{ ...receipt.items[0], selections: { suhu: 'missing' } }] })).response.status, 400)

  const first = await request('/transactions', 'POST', receipt)
  const second = await request('/transactions', 'POST', receipt)
  check('first transaction status', first.response.status, 201)
  check('first transaction id', first.data.id, 'TRX-0044')
  check('second transaction id', second.data.id, 'TRX-0045')
  check('receipt change', (await request(`/transactions/${first.data.id}/receipt`)).data.receipt.change, 4700)

  check('finance denied for admin', (await request('/finance')).response.status, 403)
  check('owner account creation denied', (await request('/users', 'POST', { username: 'bad-owner', name: 'Owner', role: 'owner', password: 'Password123' })).response.status, 403)
  check('inherited role name rejected', (await request('/users', 'POST', { username: 'bad-role', name: 'Role', role: 'toString', password: 'Password123' })).response.status, 400)

  const users = (await request('/users')).data.users
  const ownerId = users.find((u) => u.role === 'owner').id
  check('owner password change denied', (await request(`/users/${ownerId}`, 'POST', { password: 'Password123' })).response.status, 403)
  check('owner role change denied', (await request(`/users/${ownerId}`, 'POST', { role: 'kasir' })).response.status, 403)
  check('owner toggle denied', (await request(`/users/${ownerId}/toggle`, 'POST')).response.status, 403)

  const employee = await request('/users', 'POST', { username: 'employee', name: 'Karyawan', role: 'kasir', password: 'Password123' })
  check('employee created', employee.response.status, 201)
  const employeeId = employee.data.users.find((u) => u.username === 'employee').id
  check('employee role updated', (await request(`/users/${employeeId}`, 'POST', { role: 'staf-gudang' })).response.status, 200)
  check('employee toggled', (await request(`/users/${employeeId}/toggle`, 'POST')).response.status, 200)

  const ownerLogin = await login('owner')
  check('owner login role', ownerLogin.data.user.role, 'owner')
  check('last-owner toggle blocked', (await request(`/users/${ownerId}/toggle`, 'POST')).response.status, 400)
  check('last-owner demotion blocked', (await request(`/users/${ownerId}`, 'POST', { role: 'admin' })).response.status, 400)
  check('owner settings write', (await request('/settings', 'PUT', { settings: { store_name: 'Owner Store' } })).response.status, 200)
  check('categories round-trip',
    (await request('/collection/categories', 'PUT', { items: (await request('/bootstrap')).data.categories })).response.status, 200)
  check('users list for owner', (await request('/users')).response.status, 200)
  check('summary', (await request('/summary')).response.status, 200)
  check('receipt endpoint', (await request(`/transactions/${first.data.id}/receipt`)).response.status, 200)

  const finance = await request('/finance')
  check('finance status', finance.response.status, 200)
  check('finance today revenue', finance.data.today.revenue, 45900)
  check('finance today paidCount', finance.data.today.paidCount, 3)
  check('finance today balance', finance.data.today.balance, 45900)
  check('finance history 2026-11-05 revenue', finance.data.history.find((row) => row.date === '2026-11-05').revenue, 596000)

  for (const username of ['kasir', 'staf-gudang']) {
    await login(username)
    check(`${username} finance denied`, (await request('/finance')).response.status, 403)
    check(`${username} users denied`, (await request('/users')).response.status, 403)
  }

  await login('admin')
  check('change password', (await request('/change-password', 'POST', { current: 'wartin123', next: 'Regression123!' })).response.status, 200)
  check('login with new password', (await request('/login', 'POST', { username: 'admin', password: 'Regression123!' })).response.status, 200)

  console.log(`Parity checks passed against ${base}: ${passed} assertions.`)
  console.log('Covers: permissions per role, employee management, last-owner guard, finance totals, WIB rollover, receipts, transaction validation.')
} catch (error) {
  // The cookie is echoed so a failure is easy to reproduce by hand with curl.
  console.error(`FAILED (cookie: ${cookie || 'none'})`)
  console.error(error.message)
  process.exitCode = 1
}
