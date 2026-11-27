// Satu sumber kebenaran untuk label dan hak akses. Dipakai login, sidebar,
// halaman profil, dan store. Role ID sengaja tidak diubah.
export const ROLE_LABELS = {
  admin: 'Admin/Owner',
  kasir: 'Kasir',
  'staf-gudang': 'Staf Gudang',
}

export const ROLE_ACCESS = {
  admin: ['kasir', 'menu', 'kategori', 'diskon', 'stok', 'riwayat', 'barang-masuk', 'stok-opname', 'pengguna', 'pengaturan', 'profil'],
  kasir: ['kasir', 'menu', 'diskon', 'riwayat', 'profil'],
  'staf-gudang': ['stok', 'barang-masuk', 'stok-opname', 'profil'],
}

export const ROLE_DEFAULT_ROUTE = {
  admin: 'kasir',
  kasir: 'kasir',
  'staf-gudang': 'stok',
}

export const ROLE_INFO = {
  admin: {
    username: 'admin',
    icon: 'admin_panel_settings',
    tagline: 'Akses penuh toko',
    description: 'Kasir, stok, laporan, akun, dan pengaturan toko.',
    access: ['Kasir', 'Menu', 'Stok', 'Laporan', 'Akun', 'Pengaturan'],
  },
  kasir: {
    username: 'kasir',
    icon: 'point_of_sale',
    tagline: 'Fokus transaksi',
    description: 'Buka kasir, cek menu, promo, dan riwayat transaksi.',
    access: ['Kasir', 'Menu', 'Promo', 'Riwayat'],
  },
  'staf-gudang': {
    username: 'staf-gudang',
    icon: 'inventory_2',
    tagline: 'Fokus stok',
    description: 'Pantau bahan, barang masuk, dan hitung opname.',
    access: ['Stok', 'Barang masuk', 'Opname'],
  },
}
