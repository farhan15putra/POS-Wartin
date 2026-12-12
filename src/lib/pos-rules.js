const months = ['jan', 'feb', 'mar', 'apr', 'mei', 'jun', 'jul', 'agu', 'sep', 'okt', 'nov', 'des']

export function dateKey(value = new Date()) {
  if (typeof value === 'string') {
    if (/^\d{4}-\d{2}-\d{2}$/.test(value)) return value
    const match = value.trim().match(/^(\d{1,2})\s+(\S+)\s+(\d{4})$/)
    const month = match && months.indexOf(match[2].toLowerCase())
    return match && month >= 0 ? `${match[3]}-${String(month + 1).padStart(2, '0')}-${match[1].padStart(2, '0')}` : ''
  }
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Jakarta', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(value)
  return ['year', 'month', 'day'].map((type) => parts.find((p) => p.type === type).value).join('-')
}

export function promoStatus(promo, now = new Date()) {
  if (!promo?.active) return 'Nonaktif'
  let { startDate, endDate } = promo
  if (!startDate && !endDate && promo.period && promo.period !== 'Sepanjang waktu') {
    const match = promo.period.match(/^(\d{1,2}\s+\S+)(?:\s+(\d{4}))?\s*[-–]\s*(\d{1,2}\s+\S+\s+(\d{4}))$/)
    if (!match) return 'Periode tidak valid'
    startDate = dateKey(`${match[1]} ${match[2] || match[4]}`)
    endDate = dateKey(match[3])
    if (!startDate || !endDate) return 'Periode tidak valid'
  }
  if ((startDate && !/^\d{4}-\d{2}-\d{2}$/.test(startDate)) || (endDate && !/^\d{4}-\d{2}-\d{2}$/.test(endDate)) || (startDate && endDate && startDate > endDate)) return 'Periode tidak valid'
  const today = dateKey(now)
  if (startDate && today < startDate) return 'Belum mulai'
  if (endDate && today > endDate) return 'Berakhir'
  return 'Aktif'
}

export const isPromoActive = (promo, now) => promoStatus(promo, now) === 'Aktif'
export const basePrice = (item) => Math.round(Number(item.price) * (1 - Math.min(100, Math.max(0, Number(item.promoPercent ?? item.promo) || 0)) / 100))
export const lineUnit = (line) => basePrice(line) + (Number(line.extra) || 0)
export const lineTotal = (line) => lineUnit(line) * line.qty

// Per item, potongan terbesar menang. Add-on tidak mendapat diskon persen.
export function orderTotals(lines, promo, now = new Date()) {
  const subtotal = lines.reduce((sum, line) => sum + (Number(line.price) + (Number(line.extra) || 0)) * line.qty, 0)
  const menuTotal = lines.reduce((sum, line) => sum + lineTotal(line), 0)
  const menuDiscount = subtotal - menuTotal
  if (!isPromoActive(promo, now) || menuTotal < (Number(promo.min) || 0)) return { subtotal, menuTotal, menuDiscount, promoDiscount: 0, total: menuTotal, discount: menuDiscount }
  const scope = String(promo.scope || '').toLowerCase()
  const eligible = lines.filter((line) => scope === 'semua menu' || line.name.toLowerCase() === scope || line.category?.toLowerCase() === scope)
  let promoDiscount
  if (promo.type === 'amount') {
    const gross = eligible.reduce((sum, line) => sum + (Number(line.price) + (Number(line.extra) || 0)) * line.qty, 0)
    const net = eligible.reduce((sum, line) => sum + lineTotal(line), 0)
    promoDiscount = Math.max(0, Math.min(Number(promo.value) || 0, gross) - (gross - net))
  } else {
    const rate = Math.min(100, Math.max(0, Number(promo.value) || 0))
    promoDiscount = eligible.reduce((sum, line) => sum + Math.max(0, Math.round(Number(line.price) * rate / 100) - (Number(line.price) - basePrice(line))) * line.qty, 0)
  }
  const total = Math.max(0, menuTotal - promoDiscount)
  return { subtotal, menuTotal, menuDiscount, promoDiscount, total, discount: subtotal - total }
}

export function nextTransactionNumber(rows) {
  return rows.reduce((max, row) => {
    const match = String(row.id || '').match(/^TRX-(\d+)(?:-|$)/)
    return match ? Math.max(max, Number(match[1])) : max
  }, 0) + 1
}

export function productAvailable(product, ingredients) {
  if (!product || product.available === false || (product.stock ?? 1) <= 0) return false
  // ponytail: baru relasi teh yang terkonfirmasi; isi ingredientCodes dari resep saat resep lengkap tersedia.
  const codes = product.ingredientCodes ?? (['MNM-001', 'MNM-002'].includes(product.sku) ? ['BHK-019'] : [])
  return codes.every((code) => ingredients.some((item) => item.code === code && Number(item.stock) > 0))
}

export function receiptSummary(row) {
  return {
    code: `#${row.id}`, date: row.date, time: row.time, orderLabel: row.customer,
    cashier: row.cashier, items: [], subtotal: row.total, discount: 0, total: row.total,
    method: row.method, methodLabel: row.method, cash: 0, change: 0,
    summaryOnly: true, status: row.status,
  }
}
