import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { createRequire } from 'node:module'
import initSqlJs from 'sql.js'

const require = createRequire(import.meta.url)
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const dataDir = process.env.WARTIN_DATA_DIR || path.join(root, 'data')
const dbFile = path.join(dataDir, 'wartin.sqlite')
const backupDir = path.join(dataDir, 'backups')
const wasmPath = require.resolve('sql.js/dist/sql-wasm.wasm')

let database
let SQL
let inTransaction = false

const SCHEMA = `
CREATE TABLE IF NOT EXISTS users (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  username TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  role TEXT NOT NULL,
  role_label TEXT NOT NULL,
  initials TEXT NOT NULL,
  terminal TEXT NOT NULL,
  salt TEXT NOT NULL,
  password_hash TEXT NOT NULL,
  active INTEGER NOT NULL DEFAULT 1,
  created_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS products (
  id INTEGER PRIMARY KEY,
  sku TEXT NOT NULL,
  name TEXT NOT NULL,
  category TEXT NOT NULL,
  price INTEGER NOT NULL,
  promo_percent INTEGER NOT NULL DEFAULT 0,
  available INTEGER NOT NULL DEFAULT 1,
  stock INTEGER NOT NULL DEFAULT 0,
  image TEXT NOT NULL,
  groups_json TEXT NOT NULL DEFAULT '[]',
  sort_order INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS categories (
  id TEXT PRIMARY KEY,
  label TEXT NOT NULL,
  icon TEXT NOT NULL,
  sort_order INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS discounts (
  id INTEGER PRIMARY KEY,
  code TEXT NOT NULL,
  name TEXT NOT NULL,
  type TEXT NOT NULL,
  value INTEGER NOT NULL,
  scope TEXT NOT NULL,
  min_amount INTEGER NOT NULL DEFAULT 0,
  active INTEGER NOT NULL DEFAULT 1,
  period TEXT NOT NULL,
  usage INTEGER NOT NULL DEFAULT 0,
  sort_order INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS ingredients (
  id INTEGER PRIMARY KEY,
  code TEXT NOT NULL,
  name TEXT NOT NULL,
  category TEXT NOT NULL,
  unit TEXT NOT NULL,
  stock REAL NOT NULL,
  min_stock REAL NOT NULL,
  status TEXT NOT NULL,
  updated TEXT NOT NULL,
  updated_time TEXT NOT NULL,
  sort_order INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS incoming (
  id TEXT PRIMARY KEY,
  date TEXT NOT NULL,
  supplier TEXT NOT NULL,
  items INTEGER NOT NULL,
  total INTEGER NOT NULL,
  status TEXT NOT NULL,
  invoice TEXT NOT NULL,
  sort_order INTEGER NOT NULL DEFAULT 0
);
CREATE TABLE IF NOT EXISTS opname_meta (
  id INTEGER PRIMARY KEY CHECK (id = 1),
  code TEXT NOT NULL,
  officer TEXT NOT NULL,
  started TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS opname_rows (
  id INTEGER PRIMARY KEY,
  code TEXT NOT NULL,
  name TEXT NOT NULL,
  unit TEXT NOT NULL,
  system REAL NOT NULL,
  physical REAL NOT NULL,
  note TEXT NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS transactions (
  id TEXT PRIMARY KEY,
  date TEXT NOT NULL,
  time TEXT NOT NULL,
  customer TEXT NOT NULL,
  cashier TEXT NOT NULL,
  method TEXT NOT NULL,
  items INTEGER NOT NULL,
  total INTEGER NOT NULL,
  status TEXT NOT NULL,
  receipt_json TEXT NOT NULL,
  created_at TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS meta (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);
CREATE TABLE IF NOT EXISTS settings (
  key TEXT PRIMARY KEY,
  value TEXT NOT NULL
);
`

export async function openDb() {
  SQL = await initSqlJs({ locateFile: () => wasmPath })
  fs.mkdirSync(dataDir, { recursive: true })
  fs.mkdirSync(backupDir, { recursive: true })

  const bytes = fs.existsSync(dbFile) ? fs.readFileSync(dbFile) : null
  database = bytes ? new SQL.Database(bytes) : new SQL.Database()
  database.run(SCHEMA)

  // Upgrade databases created before the "active" column existed.
  const userColumns = database.exec('PRAGMA table_info(users)')[0]?.values.map((column) => column[1]) || []
  if (!userColumns.includes('active')) database.run('ALTER TABLE users ADD COLUMN active INTEGER NOT NULL DEFAULT 1')

  const count = database.exec('SELECT COUNT(*) AS n FROM products')[0]?.values[0]?.[0] ?? 0
  if (count === 0) {
    const { seedDatabase } = await import('./seed.js')
    seedDatabase(database)
  }
  const roleMigration = database.exec("SELECT value FROM meta WHERE key = 'separate_owner_role'")[0]
  if (!roleMigration) {
    const owners = database.exec("SELECT id FROM users WHERE role = 'owner' AND active = 1")[0]
    if (!owners) {
      database.run("UPDATE users SET role = 'owner', role_label = 'Owner', terminal = 'Terminal Owner' WHERE id = (SELECT id FROM users WHERE role = 'admin' AND active = 1 ORDER BY id LIMIT 1)")
    }
    database.run("UPDATE users SET role_label = 'Admin' WHERE role = 'admin'")
    database.run("INSERT INTO meta (key,value) VALUES ('separate_owner_role','1')")
  }
  persist()
  return database
}

export function persist() {
  const bytes = database.export()
  const tmp = `${dbFile}.tmp`
  fs.writeFileSync(tmp, Buffer.from(bytes))
  fs.renameSync(tmp, dbFile)
}

export function backup() {
  if (!fs.existsSync(dbFile)) return
  const stamp = new Date().toISOString().replace(/[:.]/g, '-')
  fs.copyFileSync(dbFile, path.join(backupDir, `wartin-${stamp}.sqlite`))
  const files = fs.readdirSync(backupDir).sort().reverse()
  for (const file of files.slice(7)) fs.unlinkSync(path.join(backupDir, file))
}

export function all(sql, params = []) {
  const stmt = database.prepare(sql)
  stmt.bind(params)
  const rows = []
  while (stmt.step()) rows.push(stmt.getAsObject())
  stmt.free()
  return rows
}

export function one(sql, params = []) {
  return all(sql, params)[0] || null
}

export function run(sql, params = []) {
  database.run(sql, params)
  if (!inTransaction) persist()
}

export function tx(fn) {
  database.run('BEGIN')
  inTransaction = true
  try {
    const result = fn()
    database.run('COMMIT')
    inTransaction = false
    persist()
    return result
  } catch (error) {
    database.run('ROLLBACK')
    inTransaction = false
    throw error
  }
}

export const paths = { root, dataDir, dbFile, backupDir }
