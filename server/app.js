import http from 'node:http'
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { all, one, run, tx, backup, paths } from './db.js'
import { currentUser, login, logout, me, changePassword, requireAuth, publicUser, listUsers, invalidateSessions, ROLES } from './auth.js'
import { hashPassword } from './crypto.js'
import { financeSummary } from './finance.js'
import { defaultSettings } from './seed.js'
import { basePrice, isPromoActive, lineTotal, orderTotals, productAvailable, receiptSummary } from '../src/lib/pos-rules.js'

const PORT = Number(process.env.PORT || 3001)
const HOST = process.env.WARTIN_HOST || '127.0.0.1'
const MAX_BODY = 1024 * 1024

const json = (res, status, data, extra = {}) => {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
    'Referrer-Policy': 'no-referrer',
    'X-Frame-Options': 'DENY',
    ...extra,
  })
  res.end(JSON.stringify(data))
}

const body = (req) => new Promise((resolve, reject) => {
  let text = ''
  req.on('data', (chunk) => {
    text += chunk
    if (text.length > MAX_BODY) reject(new Error('Body terlalu besar'))
  })
  req.on('end', () => {
    try {
      resolve(text ? JSON.parse(text) : {})
    } catch {
      reject(new Error('JSON tidak valid'))
    }
  })
  req.on('error', reject)
})

const num = (value) => Number(value) || 0
const bool = (value) => value === true || value === 1 || value === '1'

const collections = {
  products: {
    roles: ['admin'],
    read: () => all('SELECT * FROM products ORDER BY sort_order, id').map((r) => ({
      id: r.id,
      sku: r.sku,
      name: r.name,
      category: r.category,
      price: r.price,
      promo: r.promo_percent,
      promoPercent: r.promo_percent,
      available: bool(r.available),
      stock: r.stock,
      image: r.image,
      groups: JSON.parse(r.groups_json || '[]'),
    })),
    write: (items) => {
      tx(() => {
        run('DELETE FROM products')
        items.forEach((i, index) => run(
          'INSERT INTO products (id,sku,name,category,price,promo_percent,available,stock,image,groups_json,sort_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
          [num(i.id), String(i.sku || ''), String(i.name || ''), String(i.category || 'makanan'), num(i.price),
            num(i.promo ?? i.promoPercent), i.available === false ? 0 : 1, num(i.stock), String(i.image || ''),
            JSON.stringify(i.groups || []), index],
        ))
      })
    },
  },
  categories: {
    roles: ['admin'],
    read: () => all('SELECT id,label,icon FROM categories ORDER BY sort_order').map((r) => ({ id: r.id, label: r.label, icon: r.icon })),
    write: (items) => {
      tx(() => {
        run('DELETE FROM categories')
        items.forEach((i, index) => run('INSERT INTO categories (id,label,icon,sort_order) VALUES (?,?,?,?)',
          [String(i.id), String(i.label || ''), String(i.icon || 'restaurant'), index]))
      })
    },
  },
  discounts: {
    roles: ['admin'],
    read: () => all('SELECT * FROM discounts ORDER BY sort_order, id').map((r) => ({
      id: r.id, code: r.code, name: r.name, type: r.type, value: r.value, scope: r.scope,
      min: r.min_amount, active: bool(r.active), period: r.period, usage: r.usage,
    })),
    write: (items) => {
      tx(() => {
        run('DELETE FROM discounts')
        items.forEach((i, index) => run(
          'INSERT INTO discounts (id,code,name,type,value,scope,min_amount,active,period,usage,sort_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
          [num(i.id), String(i.code || ''), String(i.name || ''), String(i.type || 'percent'), num(i.value),
            String(i.scope || 'Semua Menu'), num(i.min), i.active ? 1 : 0, String(i.period || ''), num(i.usage), index],
        ))
      })
    },
  },
  ingredients: {
    roles: ['admin', 'staf-gudang'],
    read: () => all('SELECT * FROM ingredients ORDER BY sort_order, id').map((r) => ({
      id: r.id, code: r.code, name: r.name, category: r.category, unit: r.unit, stock: r.stock,
      min: r.min_stock, status: r.status, updated: r.updated, updatedTime: r.updated_time,
    })),
    write: (items) => {
      tx(() => {
        run('DELETE FROM ingredients')
        items.forEach((i, index) => run(
          'INSERT INTO ingredients (id,code,name,category,unit,stock,min_stock,status,updated,updated_time,sort_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
          [num(i.id), String(i.code || ''), String(i.name || ''), String(i.category || ''), String(i.unit || ''),
            num(i.stock), num(i.min), String(i.status || 'aman'), String(i.updated || ''), String(i.updatedTime || ''), index],
        ))
      })
    },
  },
  incoming: {
    roles: ['admin', 'staf-gudang'],
    read: () => all('SELECT * FROM incoming ORDER BY sort_order, id').map((r) => ({
      id: r.id, date: r.date, supplier: r.supplier, items: r.items, total: r.total, status: r.status, invoice: r.invoice,
    })),
    write: (items) => {
      tx(() => {
        run('DELETE FROM incoming')
        items.forEach((i, index) => run(
          'INSERT INTO incoming (id,date,supplier,items,total,status,invoice,sort_order) VALUES (?,?,?,?,?,?,?,?)',
          [String(i.id), String(i.date || ''), String(i.supplier || ''), num(i.items), num(i.total),
            String(i.status || 'Diterima'), String(i.invoice || ''), index],
        ))
      })
    },
  },
}

function receiptOf(id) {
  const row = one('SELECT * FROM transactions WHERE id = ?', [id])
  if (!row) return null
  try {
    const receipt = JSON.parse(row.receipt_json)
    return Array.isArray(receipt?.items) ? { ...receipt, status: row.status } : receiptSummary(row)
  } catch {
    return receiptSummary(row)
  }
}

function esc(value) {
  return String(value ?? '')
    .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;')
}

function receiptHtml(receipt) {
  const rows = (receipt.items || []).map((line) => `
    <div class="row"><span>${esc(line.qty)}x ${esc(line.name)}</span><span>${esc(formatRupiah(line.total))}</span></div>
    ${line.summary ? `<div class="note">(${esc(line.summary)})</div>` : ''}
    ${line.note ? `<div class="note">* ${esc(line.note)}</div>` : ''}`).join('')
  const settings = readSettings()
  return `<!doctype html>
<html lang="id"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Struk ${esc(receipt.code)} — POS Wartin</title>
<style>
  body{margin:0;background:#f3f4ec;color:#17332c;font-family:'Plus Jakarta Sans',system-ui,sans-serif;padding:24px}
  .toolbar{max-width:300px;margin:0 auto 16px;display:flex;gap:8px}
  button{flex:1;min-height:44px;border:0;border-radius:10px;background:#1e6b4f;color:#fff;font:600 14px inherit;cursor:pointer}
  .receipt{max-width:300px;margin:0 auto;background:#fff;padding:20px;font:12px/1.6 ui-monospace,monospace;color:#111;box-shadow:0 2px 8px rgb(0 0 0 / 12%)}
  .center{text-align:center}.bold{font-weight:700}.line{border-top:1px dashed #111;margin:10px 0}
  .row{display:flex;justify-content:space-between;gap:8px}.note{font-size:10px;padding-left:12px;font-style:italic}
  @media print{body{background:#fff;padding:0}.toolbar{display:none}.receipt{box-shadow:none;max-width:none}}
</style></head><body>
<div class="toolbar"><button onclick="window.print()">Cetak struk</button><button onclick="window.close()">Tutup</button></div>
<section class="receipt">
  <p class="center bold">*** ${esc(settings.store_name)} ${esc(settings.store_badge)} ***</p>
  <p class="center">${esc(settings.store_address)}</p>
  <p class="center">Telp: ${esc(settings.store_phone)}</p>
  <div class="line"></div>
  <div class="row"><span>No: ${esc(receipt.code)}</span><span>${esc(receipt.time)}</span></div>
  <div class="row"><span>Kasir: ${esc(receipt.cashier)}</span><span>${esc(receipt.date)}</span></div>
  <div class="row"><span>Pesanan</span><span>${esc(receipt.orderLabel)}</span></div>
  <div class="line"></div>
  ${rows}
  <div class="line"></div>
  <div class="row"><span>Subtotal</span><span>${esc(formatRupiah(receipt.subtotal))}</span></div>
  <div class="row"><span>Diskon</span><span>${esc(formatRupiah(receipt.discount))}</span></div>
  <div class="line"></div>
  <div class="row bold"><span>TOTAL</span><span>${esc(formatRupiah(receipt.total))}</span></div>
  <div class="line"></div>
  <div class="row"><span>Bayar (${esc(receipt.methodLabel)})</span><span>${esc(formatRupiah(receipt.cash || receipt.total))}</span></div>
  ${receipt.cash ? `<div class="row"><span>Kembali</span><span>${esc(formatRupiah(receipt.change))}</span></div>` : ''}
  <div class="line"></div>
  <p class="center">${esc(settings.store_footer)}</p>
  <p class="center">-- WARTIN POS v1.0 --</p>
</section>
</body></html>`
}

function formatRupiah(value) {
  return new Intl.NumberFormat('id-ID', { style: 'currency', currency: 'IDR', maximumFractionDigits: 0 })
    .format(Number(value) || 0).replace(/\u00a0/g, ' ')
}

function readSettings() {
  const rows = all('SELECT key, value FROM settings')
  return { ...defaultSettings, ...Object.fromEntries(rows.map((row) => [row.key, row.value])) }
}

function writeSettings(values) {
  tx(() => {
    for (const [key, value] of Object.entries(values)) {
      run('INSERT INTO settings (key,value) VALUES (?,?) ON CONFLICT(key) DO UPDATE SET value = excluded.value', [key, String(value ?? '')])
    }
  })
}

function bootstrap() {
  const meta = one('SELECT * FROM opname_meta WHERE id = 1')
  return {
    settings: readSettings(),
    products: collections.products.read(),
    categories: collections.categories.read(),
    discounts: collections.discounts.read(),
    ingredients: collections.ingredients.read(),
    incoming: collections.incoming.read(),
    opname: {
      code: meta?.code || '',
      officer: meta?.officer || '',
      started: meta?.started || '',
      rows: all('SELECT * FROM opname_rows ORDER BY id').map((r) => ({
        id: r.id, code: r.code, name: r.name, unit: r.unit, system: r.system, physical: r.physical, note: r.note,
      })),
    },
    transactions: all('SELECT id,date,time,customer,cashier,method,items,total,status FROM transactions ORDER BY id DESC').map((r) => ({
      id: r.id, time: r.time, date: r.date, customer: r.customer, cashier: r.cashier,
      method: r.method, items: r.items, total: r.total, status: r.status,
    })),
    orderNumber: num(one("SELECT value FROM meta WHERE key = 'order_number'")?.value) || 42,
    fetchedAt: new Date().toISOString(),
  }
}

function initialsOf(name) {
  return String(name || '').trim().split(/\s+/).slice(0, 2).map((word) => word[0] || '').join('').toUpperCase() || 'US'
}

function guardLastOwner(userId, nextRole, active) {
  const owners = all("SELECT id FROM users WHERE role = 'owner' AND active = 1")
  if (owners.length === 1 && owners[0].id === userId && (nextRole !== 'owner' || !active)) {
    throw new Error('Minimal harus ada satu Owner yang aktif.')
  }
}

function summary() {
  const today = new Intl.DateTimeFormat('id-ID', { day: '2-digit', month: 'short', year: 'numeric' }).format(new Date())
  const rows = all('SELECT id,date,time,customer,total,status FROM transactions ORDER BY id DESC')
  const todayRows = rows.filter((row) => row.date === today)
  return {
    date: today,
    revenue: todayRows.filter((row) => row.status === 'Lunas').reduce((sum, row) => sum + row.total, 0),
    count: todayRows.length,
    unpaid: rows.filter((row) => row.status === 'Belum Lunas').length,
    recent: rows.slice(0, 3).map((row) => ({
      id: row.id, customer: row.customer, total: row.total, status: row.status, time: row.time,
    })),
  }
}

const MIME = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8', '.json': 'application/json; charset=utf-8',
  '.webmanifest': 'application/manifest+json', '.png': 'image/png', '.webp': 'image/webp',
  '.jpg': 'image/jpeg', '.svg': 'image/svg+xml', '.ico': 'image/x-icon', '.woff2': 'font/woff2',
}

function serveStatic(req, res, pathname) {
  const dist = path.join(paths.root, 'dist')
  if (!fs.existsSync(dist)) {
    res.writeHead(503, { 'Content-Type': 'text/plain; charset=utf-8' })
    res.end('Belum ada build. Jalankan: npm run build')
    return
  }
  const requested = pathname === '/' ? '/index.html' : pathname
  let file = path.normalize(path.join(dist, requested)).replace(/^(\.\.(\/|\\|$))+/, '')
  if (!file.startsWith(dist)) file = path.join(dist, 'index.html')
  if (!fs.existsSync(file) || fs.statSync(file).isDirectory()) file = path.join(dist, 'index.html')
  res.writeHead(200, {
    'Content-Type': MIME[path.extname(file)] || 'application/octet-stream',
    'Cache-Control': 'no-cache',
    'X-Content-Type-Options': 'nosniff',
    'Referrer-Policy': 'no-referrer',
    'X-Frame-Options': 'DENY',
    'Content-Security-Policy': "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; font-src 'self' https://fonts.gstatic.com data:; img-src 'self' data: https:; connect-src 'self'; object-src 'none'; frame-ancestors 'none'",
  })
  fs.createReadStream(file).pipe(res)
}

async function route(req, res) {
  const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`)
  const pathname = url.pathname
  const method = req.method

  if (pathname === '/api/health' && method === 'GET') return json(res, 200, { ok: true })

  if (pathname === '/api/login' && method === 'POST') return login(req, res, await body(req))
  if (pathname === '/api/logout' && method === 'POST') return logout(req, res)
  if (pathname === '/api/me' && method === 'GET') return me(req, res)
  if (pathname === '/api/change-password' && method === 'POST') return changePassword(req, res, await body(req))

  if (pathname === '/api/bootstrap' && method === 'GET') {
    if (!requireAuth(req, res)) return
    return json(res, 200, bootstrap())
  }

  const collectionMatch = pathname.match(/^\/api\/collection\/(products|categories|discounts|ingredients|incoming)$/)
  if (collectionMatch && method === 'PUT') {
    const user = requireAuth(req, res, collections[collectionMatch[1]].roles)
    if (!user) return
    const payload = await body(req)
    if (!Array.isArray(payload.items)) return json(res, 400, { error: 'Format items tidak valid.' })
    collections[collectionMatch[1]].write(payload.items)
    return json(res, 200, { ok: true, count: payload.items.length })
  }

  const availability = pathname.match(/^\/api\/products\/(\d+)\/availability$/)
  if (availability && method === 'POST') {
    const user = requireAuth(req, res, ['admin', 'kasir'])
    if (!user) return
    const payload = await body(req)
    run('UPDATE products SET available = ? WHERE id = ?', [payload.available ? 1 : 0, Number(availability[1])])
    return json(res, 200, { ok: true })
  }

  if (pathname === '/api/opname' && method === 'PUT') {
    const user = requireAuth(req, res, ['admin', 'staf-gudang'])
    if (!user) return
    const payload = await body(req)
    if (!Array.isArray(payload.rows)) return json(res, 400, { error: 'Format rows tidak valid.' })
    tx(() => {
      run('DELETE FROM opname_rows')
      payload.rows.forEach((r) => run('INSERT INTO opname_rows (id,code,name,unit,system,physical,note) VALUES (?,?,?,?,?,?,?)',
        [num(r.id), String(r.code || ''), String(r.name || ''), String(r.unit || ''), num(r.system), num(r.physical), String(r.note || '')]))
    })
    return json(res, 200, { ok: true })
  }

  if (pathname === '/api/transactions' && method === 'POST') {
    const user = requireAuth(req, res, ['admin', 'kasir'])
    if (!user) return
    const receipt = await body(req)
    if (!Array.isArray(receipt.items) || !receipt.items.length || !['cash', 'qris', 'transfer'].includes(receipt.method)) return json(res, 400, { error: 'Pesanan atau metode pembayaran tidak valid.' })
    const products = collections.products.read()
    const ingredients = collections.ingredients.read()
    const lines = []
    for (const item of receipt.items) {
      const product = products.find((p) => p.id === item.id)
      if (!productAvailable(product, ingredients)) return json(res, 400, { error: `${product?.name || 'Menu'} tidak tersedia.` })
      if (!Number.isInteger(item.qty) || item.qty <= 0) return json(res, 400, { error: 'Jumlah item tidak valid.' })
      let extra = 0
      for (const group of product.groups) {
        const selected = item.selections?.[group.id] ?? group.options.filter((o) => o.isDefault).map((o) => o.id)
        const ids = Array.isArray(selected) ? selected : [selected]
        if ((group.required && !ids.length) || (group.type === 'single' && ids.length > 1) || new Set(ids).size !== ids.length || ids.some((id) => !group.options.some((o) => o.id === id))) return json(res, 400, { error: 'Pilihan varian tidak valid.' })
        extra += group.options.filter((o) => ids.includes(o.id)).reduce((sum, o) => sum + num(o.extraPrice), 0)
      }
      if (extra !== Number(item.extra || 0)) return json(res, 400, { error: 'Harga tambahan berubah. Pilih ulang varian menu.' })
      lines.push({ ...product, qty: item.qty, extra })
    }
    const promo = receipt.promoCode ? collections.discounts.read().find((p) => p.code === receipt.promoCode) : null
    if (receipt.promoCode && (!isPromoActive(promo) || orderTotals(lines).menuTotal < promo.min)) return json(res, 400, { error: 'Promo tidak aktif atau minimum belanja belum terpenuhi.' })
    const totals = orderTotals(lines, promo)
    if (totals.total !== receipt.total || totals.subtotal !== receipt.subtotal || totals.discount !== receipt.discount) return json(res, 400, { error: 'Harga berubah. Periksa pesanan sebelum membayar kembali.' })
    if (receipt.method === 'cash' && (!Number.isFinite(receipt.cash) || receipt.cash < totals.total)) return json(res, 400, { error: 'Uang diterima kurang dari total pembayaran.' })
    receipt.cashier = user.name
    receipt.menuDiscount = totals.menuDiscount
    receipt.promoDiscount = totals.promoDiscount
    receipt.change = receipt.method === 'cash' ? receipt.cash - totals.total : 0
    const created = tx(() => {
      const numbers = all('SELECT id FROM transactions').map((r) => parseInt(String(r.id).replace(/\D/g, ''), 10) || 0)
      const next = Math.max(0, ...numbers) + 1
      const id = `TRX-${String(next).padStart(4, '0')}`
      const now = new Date()
      const date = new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', day: '2-digit', month: 'short', year: 'numeric' }).format(now)
      const time = new Intl.DateTimeFormat('id-ID', { timeZone: 'Asia/Jakarta', hour: '2-digit', minute: '2-digit', hour12: false }).format(now)
      const stored = { ...receipt, code: `#${id}`, date, time: `${time} WIB`, items: receipt.items.map((item, index) => ({ ...item, name: lines[index].name, unit: basePrice(lines[index]) + lines[index].extra, originalUnit: Number(lines[index].price) + lines[index].extra, originalTotal: (Number(lines[index].price) + lines[index].extra) * lines[index].qty, total: lineTotal(lines[index]), itemDiscount: ((Number(lines[index].price) + lines[index].extra) * lines[index].qty) - lineTotal(lines[index]) })) }
      run('INSERT INTO transactions (id,date,time,customer,cashier,method,items,total,status,receipt_json,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
        [id, date, time, String(stored.orderLabel || ''), String(stored.cashier || ''), String(stored.methodLabel || stored.method || ''),
          stored.items.reduce((sum, item) => sum + item.qty, 0), num(stored.total), 'Lunas', JSON.stringify(stored), now.toISOString()])
      run("INSERT INTO meta (key,value) VALUES ('order_number',?) ON CONFLICT(key) DO UPDATE SET value = excluded.value", [String(next + 1)])
      return { id, code: `#${id}` }
    })
     return json(res, 201, { ...created, promoCode: receipt.promoCode || '' })
  }

  const statusMatch = pathname.match(/^\/api\/transactions\/([^/]+)\/status$/)
  if (statusMatch && method === 'POST') {
    const user = requireAuth(req, res, ['admin', 'kasir'])
    if (!user) return
    const payload = await body(req)
    if (!['Lunas', 'Belum Lunas', 'Dibatalkan'].includes(payload.status)) {
      return json(res, 400, { error: 'Status tidak dikenal.' })
    }
    run('UPDATE transactions SET status = ? WHERE id = ?', [payload.status, decodeURIComponent(statusMatch[1])])
    return json(res, 200, { ok: true })
  }

  if (pathname === '/api/summary' && method === 'GET') {
    if (!requireAuth(req, res, ['admin', 'kasir'])) return
    return json(res, 200, summary())
  }

  if (pathname === '/api/finance' && method === 'GET') {
    if (!requireAuth(req, res, ['owner'])) return
    return json(res, 200, financeSummary(
      all('SELECT date,total,status FROM transactions'),
      all('SELECT date,total,status FROM incoming'),
    ))
  }

  if (pathname === '/api/settings' && method === 'GET') {
    if (!requireAuth(req, res, ['admin'])) return
    return json(res, 200, { settings: readSettings() })
  }

  if (pathname === '/api/settings' && method === 'PUT') {
    if (!requireAuth(req, res, ['admin'])) return
    const payload = await body(req)
    writeSettings(payload.settings || payload)
    return json(res, 200, { ok: true, settings: readSettings() })
  }

  if (pathname === '/api/users' && method === 'GET') {
    if (!requireAuth(req, res, ['admin'])) return
    return json(res, 200, { users: listUsers() })
  }

  if (pathname === '/api/users' && method === 'POST') {
    const user = requireAuth(req, res, ['admin'])
    if (!user) return
    const payload = await body(req)
    const username = String(payload.username || '').trim().toLowerCase()
    const name = String(payload.name || '').trim()
    const role = String(payload.role || '')
    const password = String(payload.password || '')
    if (!username || !name || !Object.hasOwn(ROLES, role)) return json(res, 400, { error: 'Username, nama, dan role wajib diisi.' })
    if (role === 'owner' && user.role !== 'owner') return json(res, 403, { error: 'Hanya owner yang dapat mengelola akun owner.' })
    if (password.length < 8) return json(res, 400, { error: 'Kata sandi minimal 8 karakter.' })
    if (one('SELECT id FROM users WHERE lower(username) = ?', [username])) return json(res, 400, { error: 'Username sudah dipakai.' })
    const { salt, hash } = hashPassword(password)
    run('INSERT INTO users (username,name,role,role_label,initials,terminal,salt,password_hash,active,created_at) VALUES (?,?,?,?,?,?,?,?,?,?)',
      [username, name, role, ROLES[role], initialsOf(name), `Terminal ${ROLES[role]}`, salt, hash, 1, new Date().toISOString()])
    return json(res, 201, { ok: true, users: listUsers() })
  }

  const userToggle = pathname.match(/^\/api\/users\/(\d+)\/toggle$/)
  if (userToggle && method === 'POST') {
    const user = requireAuth(req, res, ['admin'])
    if (!user) return
    const id = Number(userToggle[1])
    const row = one('SELECT * FROM users WHERE id = ?', [id])
    if (!row) return json(res, 404, { error: 'Akun tidak ditemukan.' })
    if (row.role === 'owner' && user.role !== 'owner') return json(res, 403, { error: 'Hanya owner yang dapat mengelola akun owner.' })
    const active = row.active === 0 ? 1 : 0
    try {
      guardLastOwner(id, row.role, active)
    } catch (error) {
      return json(res, 400, { error: error.message })
    }
    run('UPDATE users SET active = ? WHERE id = ?', [active, id])
    if (!active) invalidateSessions(id)
    return json(res, 200, { ok: true, active })
  }

  const userUpdate = pathname.match(/^\/api\/users\/(\d+)$/)
  if (userUpdate && method === 'POST') {
    const user = requireAuth(req, res, ['admin'])
    if (!user) return
    const id = Number(userUpdate[1])
    const row = one('SELECT * FROM users WHERE id = ?', [id])
    if (!row) return json(res, 404, { error: 'Akun tidak ditemukan.' })
    const payload = await body(req)
    const name = String(payload.name ?? row.name).trim() || row.name
    if (payload.role !== undefined && !Object.hasOwn(ROLES, payload.role)) return json(res, 400, { error: 'Peran tidak valid.' })
    const role = payload.role ?? row.role
    if ((row.role === 'owner' || role === 'owner') && user.role !== 'owner') return json(res, 403, { error: 'Hanya owner yang dapat mengelola akun owner.' })
    const active = payload.active === undefined ? row.active !== 0 : Boolean(payload.active)
    try {
      guardLastOwner(id, role, active)
    } catch (error) {
      return json(res, 400, { error: error.message })
    }
    if (payload.password && String(payload.password).length < 8) return json(res, 400, { error: 'Kata sandi minimal 8 karakter.' })
    tx(() => {
      run('UPDATE users SET name = ?, role = ?, role_label = ?, initials = ?, terminal = ?, active = ? WHERE id = ?',
        [name, role, ROLES[role], initialsOf(name), `Terminal ${ROLES[role]}`, active ? 1 : 0, id])
      if (payload.password) {
        const { salt, hash } = hashPassword(String(payload.password))
        run('UPDATE users SET salt = ?, password_hash = ? WHERE id = ?', [salt, hash, id])
        invalidateSessions(id)
      }
    })
    return json(res, 200, { ok: true, users: listUsers() })
  }

  const receiptMatch = pathname.match(/^\/api\/transactions\/([^/]+)\/receipt$/)
  if (receiptMatch && method === 'GET') {
    if (!requireAuth(req, res, ['admin', 'kasir'])) return
    const receipt = receiptOf(decodeURIComponent(receiptMatch[1]))
    if (!receipt) return json(res, 404, { error: 'Transaksi tidak ditemukan.' })
    return json(res, 200, { receipt })
  }

  const printMatch = pathname.match(/^\/receipt\/([^/]+)$/)
  if (printMatch && method === 'GET') {
    if (!requireAuth(req, res, ['admin', 'kasir'])) return
    const receipt = receiptOf(decodeURIComponent(printMatch[1]))
    if (!receipt) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
      res.end('Struk tidak ditemukan.')
      return
    }
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store' })
    res.end(receiptHtml(receipt))
    return
  }

  if (pathname.startsWith('/api/')) return json(res, 404, { error: 'Endpoint tidak ditemukan.' })
  if (method === 'GET' || method === 'HEAD') return serveStatic(req, res, pathname)
  return json(res, 405, { error: 'Metode tidak diizinkan.' })
}

export function createServer() {
  return http.createServer((req, res) => {
    route(req, res).catch((error) => {
      json(res, 500, { error: error.message || 'Kesalahan server.' })
    })
  })
}

export function start() {
  const server = createServer()
  server.listen(PORT, HOST, () => {
    backup()
    console.log(`POS Wartin siap di http://${HOST}:${PORT} (SQLite: ${paths.dbFile})`)
  })
  return server
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) start()
