import { hashPassword } from './crypto.js'

const g = (id, name, type, required, options) => ({ id, name, type, required, options })
const o = (id, name, extraPrice = 0, isDefault = false) => ({ id, name, extraPrice, isDefault })

const products = [
  [1, 'MKN-001', 'Nasi Goreng Spesial', 'makanan', 28000, 0, 1, 12, '/menu-nasigorengspesial.webp', [
    g('pedas', 'Level Pedas', 'single', true, [o('tidak', 'Tidak pedas', 0, true), o('sedang', 'Sedang'), o('pedas', 'Pedas')]),
    g('telur', 'Telur', 'single', true, [o('ceplok', 'Ceplok', 0, true), o('dadar', 'Dadar'), o('tanpa', 'Tanpa telur')]),
    g('addon', 'Add-on', 'multi', false, [o('telur_extra', 'Telur extra', 4000), o('sosis', 'Sosis', 5000), o('kerupuk', 'Kerupuk', 2000)]),
  ]],
  [2, 'MKN-002', 'Bakso Campur Urat', 'makanan', 26000, 0, 1, 10, 'https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=600&q=80', [
    g('pedas', 'Level Pedas', 'single', true, [o('tidak', 'Tidak pedas', 0, true), o('sedang', 'Sedang'), o('pedas', 'Pedas')]),
    g('isian', 'Isian Mie', 'single', true, [o('campur', 'Campur', 0, true), o('bihun', 'Bihun'), o('mie_kuning', 'Mie kuning')]),
    g('addon', 'Add-on', 'multi', false, [o('bakso_extra', 'Bakso extra', 6000), o('pangsit', 'Pangsit', 4000)]),
  ]],
  [3, 'MKN-003', 'Mie Goreng Telur', 'makanan', 20000, 0, 1, 14, 'https://images.unsplash.com/photo-1603133872878-684f208fb84b?auto=format&fit=crop&w=600&q=80', [
    g('pedas', 'Level Pedas', 'single', true, [o('tidak', 'Tidak pedas', 0, true), o('sedang', 'Sedang'), o('pedas', 'Pedas')]),
    g('addon', 'Add-on', 'multi', false, [o('telur_extra', 'Telur extra', 4000), o('sosis', 'Sosis', 5000)]),
  ]],
  [4, 'CML-001', 'Roti Bakar Coklat Keju', 'camilan', 22000, 0, 0, 0, 'https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=600&q=80', [
    g('addon', 'Add-on', 'multi', false, [o('keju_extra', 'Keju extra', 4000), o('skm', 'Susu kental manis', 2000), o('meses', 'Meses', 2000), o('es_krim', 'Es krim', 6000)]),
  ]],
  [5, 'CML-002', 'Keripik Kentang', 'camilan', 10000, 0, 1, 30, 'https://images.unsplash.com/photo-1599490659213-e2b9527bd087?auto=format&fit=crop&w=600&q=80', [
    g('rasa', 'Rasa', 'single', true, [o('original', 'Original', 0, true), o('bbq', 'BBQ'), o('balado', 'Balado')]),
  ]],
  [6, 'KOP-001', 'Kopi Susu Gula Aren', 'minuman', 18000, 15, 1, 20, 'https://images.unsplash.com/photo-1461023058943-07fcbe16d735?auto=format&fit=crop&w=600&q=80', [
    g('suhu', 'Suhu', 'single', true, [o('ice', 'Ice', 0, true), o('hot', 'Hot')]),
    g('gula', 'Gula', 'single', true, [o('normal', 'Normal', 0, true), o('less_sugar', 'Less sugar'), o('no_sugar', 'No sugar')]),
    g('addon', 'Add-on', 'multi', false, [o('shot', 'Shot espresso', 5000)]),
  ]],
  [7, 'MNM-001', 'Teh Panas', 'minuman', 6000, 0, 1, 25, 'https://images.unsplash.com/photo-1544787219-7f47ccb76574?auto=format&fit=crop&w=600&q=80', [
    g('rasa', 'Rasa', 'single', true, [o('manis', 'Manis', 0, true), o('tawar', 'Tawar'), o('less_sugar', 'Less sugar')]),
  ]],
  [8, 'MNM-002', 'Es Teh', 'minuman', 8000, 0, 1, 25, 'https://images.unsplash.com/photo-1556679343-c7306c1976bc?auto=format&fit=crop&w=600&q=80', [
    g('rasa', 'Rasa', 'single', true, [o('manis', 'Manis', 0, true), o('tawar', 'Tawar'), o('less_sugar', 'Less sugar')]),
    g('es', 'Es', 'single', true, [o('normal', 'Normal', 0, true), o('less_ice', 'Less ice'), o('tanpa_es', 'Tanpa es')]),
    g('ukuran', 'Ukuran', 'single', true, [o('regular', 'Regular', 0, true), o('jumbo', 'Jumbo', 4000)]),
  ]],
  [9, 'MNM-003', 'Matcha Latte', 'minuman', 24000, 0, 1, 15, 'https://images.unsplash.com/photo-1515823064-d6e0c04616a7?auto=format&fit=crop&w=600&q=80', [
    g('ukuran', 'Ukuran', 'single', true, [o('regular', 'Regular', 0, true), o('large', 'Large', 3000)]),
    g('suhu', 'Suhu', 'single', true, [o('ice', 'Ice', 0, true), o('hot', 'Hot')]),
    g('gula', 'Gula', 'single', true, [o('normal', 'Normal', 0, true), o('less_sugar', 'Less sugar'), o('no_sugar', 'No sugar')]),
    g('topping', 'Topping', 'multi', false, [o('boba', 'Boba', 5000), o('pudding', 'Pudding', 4000)]),
  ]],
  [10, 'MNM-004', 'Air Mineral', 'minuman', 5000, 0, 1, 50, 'https://images.unsplash.com/photo-1523362628745-0c100150b504?auto=format&fit=crop&w=600&q=80', []],
]

const categories = [
  ['semua', 'Semua Menu', 'apps', 0],
  ['makanan', 'Makanan', 'dinner_dining', 1],
  ['minuman', 'Minuman', 'coffee', 2],
  ['camilan', 'Camilan', 'bakery_dining', 3],
]

const discounts = [
  [1, 'PROMO15', 'Promo Kopi Sore', 'percent', 15, 'Kopi Susu Gula Aren', 0, 1, 'Sepanjang waktu', 42],
  [2, 'HEMAT5K', 'Potongan Rp 5.000', 'amount', 5000, 'Semua Menu', 30000, 1, 'Sepanjang waktu', 118],
  [3, 'PAKETDUO', 'Paket Duo Minuman', 'percent', 20, 'Minuman', 0, 0, 'Sepanjang waktu', 205],
]

const ingredients = [
  [1, 'BHK-001', 'Biji Kopi Arabika Gayo', 'Kopi', 'Kg', 1.2, 3, 'menipis', '08 Nov 2026', '09:30'],
  [2, 'BHK-008', 'Susu Fresh Milk UHT', 'Dairy', 'Liter', 4, 12, 'menipis', '08 Nov 2026', '10:15'],
  [3, 'BHK-012', 'Gula Aren Cair Organik', 'Sirup & Pemanis', 'Liter', 0.8, 2.5, 'menipis', '07 Nov 2026', '17:00'],
  [4, 'BHK-019', 'Teh Melati Premium', 'Teh', 'Gram', 0, 500, 'habis', '08 Nov 2026', '08:00'],
  [5, 'BHK-024', 'Cup Plastik 16oz + Tutup', 'Kemasan', 'Pcs', 45, 100, 'menipis', '03 Nov 2026', '11:20'],
  [6, 'BHK-031', 'Beras Pandan Wangi', 'Bahan Makanan', 'Kg', 28, 10, 'aman', '07 Nov 2026', '14:00'],
  [7, 'BHK-015', 'Sirup Karamel 750ml', 'Sirup & Pemanis', 'Botol', 8, 3, 'aman', '02 Nov 2026', '16:45'],
  [8, 'BHK-026', 'Roti Tawar Gandum', 'Bakery', 'Pack', 15, 5, 'aman', '08 Nov 2026', '07:00'],
]

const incoming = [
  ['GRN-0081', '05 Nov 2026', 'CV Kopi Nusantara', 3, 2450000, 'Diterima', 'INV-2026-1105'],
  ['GRN-0080', '04 Nov 2026', 'PT Dairy Segar', 2, 1180000, 'Diterima', 'INV-2026-1104'],
  ['GRN-0079', '03 Nov 2026', 'Toko Kemasan Jaya', 4, 860000, 'Menunggu', 'INV-2026-1103'],
  ['GRN-0078', '02 Nov 2026', 'Bahan Pokok Makmur', 5, 3120000, 'Diterima', 'INV-2026-1102'],
  ['GRN-0077', '01 Nov 2026', 'CV Kopi Nusantara', 2, 1740000, 'Diterima', 'INV-2026-1101'],
]

const opnameRows = [
  [1, 'BHK-001', 'Biji Kopi Arabika Gayo', 'Kg', 1.2, 1.2, ''],
  [2, 'BHK-008', 'Susu Fresh Milk UHT', 'Liter', 4, 3.5, 'Sebagian bocor'],
  [3, 'BHK-012', 'Gula Aren Cair Organik', 'Liter', 0.8, 0.8, ''],
  [4, 'BHK-019', 'Teh Melati Premium', 'Gram', 0, 0, ''],
  [5, 'BHK-024', 'Cup Plastik 16oz + Tutup', 'Pcs', 45, 43, '2 rusak'],
  [6, 'BHK-031', 'Beras Pandan Wangi', 'Kg', 28, 28, ''],
]

const transactions = [
  ['TRX-0042', '05 Nov 2026', '14:22', 'Meja 04', 'Siti Rahma', 'Tunai', 4, 86000, 'Lunas'],
  ['TRX-0041', '05 Nov 2026', '14:05', 'Take away', 'Siti Rahma', 'QRIS', 2, 42000, 'Belum Lunas'],
  ['TRX-0040', '05 Nov 2026', '13:48', 'Meja 02', 'Budi Santoso', 'Transfer', 6, 152000, 'Lunas'],
  ['TRX-0039', '05 Nov 2026', '13:30', 'Meja 07', 'Siti Rahma', 'Tunai', 3, 64000, 'Dibatalkan'],
  ['TRX-0038', '05 Nov 2026', '13:12', 'Meja 01', 'Budi Santoso', 'QRIS', 5, 98000, 'Lunas'],
  ['TRX-0037', '05 Nov 2026', '12:55', 'Take away', 'Siti Rahma', 'Tunai', 1, 18000, 'Belum Lunas'],
  ['TRX-0036', '05 Nov 2026', '12:40', 'Meja 05', 'Budi Santoso', 'Tunai', 8, 214000, 'Lunas'],
  ['TRX-0035', '05 Nov 2026', '12:20', 'Meja 03', 'Siti Rahma', 'QRIS', 2, 46000, 'Lunas'],
]

const users = [
  ['owner', 'Owner', 'owner', 'Owner', 'OW', 'Terminal Owner'],
  ['admin', 'Admin', 'admin', 'Admin', 'AD', 'Terminal Admin'],
  ['kasir', 'Kasir', 'kasir', 'Kasir', 'KS', 'Terminal Kasir'],
  ['staf-gudang', 'Staf Gudang', 'staf-gudang', 'Staf Gudang', 'SG', 'Terminal Gudang'],
]

export function seedDatabase(db) {
  db.run('BEGIN')
  const now = new Date().toISOString()

  products.forEach((p, index) => {
    db.run('INSERT INTO products (id, sku, name, category, price, promo_percent, available, stock, image, groups_json, sort_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
      [p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], p[8], JSON.stringify(p[9]), index])
  })
  for (const c of categories) db.run('INSERT INTO categories (id,label,icon,sort_order) VALUES (?,?,?,?)', c)
  discounts.forEach((d, index) => db.run('INSERT INTO discounts (id,code,name,type,value,scope,min_amount,active,period,usage,sort_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)', [...d, index]))
  ingredients.forEach((i, index) => db.run('INSERT INTO ingredients (id,code,name,category,unit,stock,min_stock,status,updated,updated_time,sort_order) VALUES (?,?,?,?,?,?,?,?,?,?,?)', [...i, index]))
  incoming.forEach((g, index) => db.run('INSERT INTO incoming (id,date,supplier,items,total,status,invoice,sort_order) VALUES (?,?,?,?,?,?,?,?)', [...g, index]))
  db.run('INSERT INTO opname_meta (id,code,officer,started) VALUES (1,?,?,?)', ['OPN-2026-11-05', 'Budi Santoso', '05 Nov 2026, 08:00'])
  for (const r of opnameRows) db.run('INSERT INTO opname_rows (id,code,name,unit,system,physical,note) VALUES (?,?,?,?,?,?,?)', r)

  const productNames = products.map((p) => p[2])
  for (const t of transactions) {
    const perItem = Math.floor(t[7] / Math.max(1, t[6]))
    const items = Array.from({ length: t[6] }, (_, index) => {
      const total = index === t[6] - 1 ? t[7] - perItem * (t[6] - 1) : perItem
      return { name: productNames[index % productNames.length], qty: 1, unit: total, total, summary: '', note: '' }
    })
    const receipt = {
      code: `#${t[0]}`, orderLabel: t[3], cashier: t[4], date: t[1], time: t[2],
      items, subtotal: t[7], discount: 0, total: t[7], method: t[5],
      methodLabel: t[5], cash: 0, change: 0,
    }
    db.run('INSERT INTO transactions (id,date,time,customer,cashier,method,items,total,status,receipt_json,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?)',
      [t[0], t[1], t[2], t[3], t[4], t[5], t[6], t[7], t[8], JSON.stringify(receipt), now])
  }

  // Default password is intentionally the same as the old demo password.
  // Change it after first login with POST /api/change-password.
  for (const [username, name, role, roleLabel, initials, terminal] of users) {
    const { salt, hash } = hashPassword('wartin123')
    db.run('INSERT INTO users (username,name,role,role_label,initials,terminal,salt,password_hash,active,created_at) VALUES (?,?,?,?,?,?,?,?,?,?)',
      [username, name, role, roleLabel, initials, terminal, salt, hash, 1, now])
  }

  for (const [key, value] of Object.entries(defaultSettings)) db.run('INSERT INTO settings (key,value) VALUES (?,?)', [key, value])

  db.run('INSERT INTO meta (key,value) VALUES (?,?)', ['seeded_at', now])
  db.run('COMMIT')
}

export const defaultPassword = 'wartin123'

export const defaultSettings = {
  store_name: 'SOKIN WARTIN',
  store_badge: 'F&B POS',
  store_tagline: 'Point of Sale System',
  store_address: 'Jl. Melati No. 12, Bandung',
  store_phone: '0812-3456-7890',
  store_footer: 'Terima kasih atas kunjungan Anda',
}
