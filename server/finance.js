import { dateKey } from '../src/lib/pos-rules.js'

export function financeSummary(transactions, incoming, now = new Date()) {
  const today = dateKey(now)
  const days = new Map()
  const day = (date) => {
    if (!days.has(date)) days.set(date, { date, revenue: 0, purchases: 0, paidCount: 0, unpaid: 0, cancelledCount: 0 })
    return days.get(date)
  }
  day(today)
  for (const row of transactions) {
    const date = dateKey(row.date)
    if (!date) continue
    const entry = day(date)
    if (row.status === 'Lunas') {
      entry.revenue += row.total
      entry.paidCount += 1
    } else if (row.status === 'Belum Lunas') entry.unpaid += row.total
    else if (row.status === 'Dibatalkan') entry.cancelledCount += 1
  }
  for (const row of incoming) {
    const date = dateKey(row.date)
    if (date && row.status === 'Diterima') day(date).purchases += row.total
  }
  // ponytail: selisih penjualan dan penerimaan barang, bukan laba; tambah HPP dan biaya operasional saat pencatatannya tersedia.
  const history = [...days.values()].sort((a, b) => b.date.localeCompare(a.date))
    .map((entry) => ({ ...entry, balance: entry.revenue - entry.purchases }))
  return { today: history.find((entry) => entry.date === today), history }
}
