export function formatCurrency(value) {
  // Intl emits a non-breaking space after "Rp". Normalize to a plain space so
  // copy/paste and search behave consistently across every screen.
  return new Intl.NumberFormat('id-ID', { style: 'currency', currency: 'IDR', maximumFractionDigits: 0 })
    .format(Number(value) || 0)
    .replace(/\u00a0/g, ' ')
}

export function formatDate(date) {
  return new Intl.DateTimeFormat('id-ID', { day: '2-digit', month: 'short', year: 'numeric' }).format(date)
}

export function formatTime(date) {
  return new Intl.DateTimeFormat('id-ID', { hour: '2-digit', minute: '2-digit', hour12: false }).format(date)
}
