import { all, one, run } from './db.js'
import { hashPassword, randomToken, verifyPassword } from './crypto.js'

export { ROLE_LABELS as ROLES } from '../src/lib/roles.js'

const COOKIE = 'wartin_session'
const SESSION_MS = 8 * 60 * 60 * 1000
const MAX_ATTEMPTS = 5
const WINDOW_MS = 15 * 60 * 1000

const sessions = new Map()
const attempts = new Map()

export function publicUser(row) {
  if (!row) return null
  return {
    name: row.name,
    role: row.role,
    roleLabel: row.role === 'owner' ? 'Owner' : row.role_label,
    initials: row.initials,
    terminal: row.terminal,
    active: row.active !== 0,
  }
}

function cookies(req) {
  const out = {}
  for (const part of String(req.headers.cookie || '').split(';')) {
    const i = part.indexOf('=')
    if (i > 0) out[part.slice(0, i).trim()] = decodeURIComponent(part.slice(i + 1).trim())
  }
  return out
}

export function currentUser(req) {
  const token = cookies(req)[COOKIE]
  const session = sessions.get(token)
  if (!session || session.expires < Date.now()) {
    if (session) sessions.delete(token)
    return null
  }
  return one('SELECT * FROM users WHERE id = ? AND active = 1', [session.userId])
}

export function requireAuth(req, res, roles) {
  const user = currentUser(req)
  if (!user) {
    res.writeHead(401, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'Sesi berakhir. Silakan masuk lagi.' }))
    return null
  }
  if (roles && user.role !== 'owner' && !roles.includes(user.role)) {
    res.writeHead(403, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'Akses tidak diizinkan untuk akun ini.' }))
    return null
  }
  return user
}

function clientIp(req) {
  return req.socket.remoteAddress || 'unknown'
}

function tooManyAttempts(req) {
  const key = clientIp(req)
  const entry = attempts.get(key)
  if (!entry || entry.reset < Date.now()) {
    attempts.set(key, { count: 0, reset: Date.now() + WINDOW_MS })
    return false
  }
  return entry.count >= MAX_ATTEMPTS
}

function noteAttempt(req) {
  const key = clientIp(req)
  const entry = attempts.get(key) || { count: 0, reset: Date.now() + WINDOW_MS }
  entry.count += 1
  attempts.set(key, entry)
}

function sessionCookie(token, maxAge = Math.floor(SESSION_MS / 1000)) {
  return `${COOKIE}=${encodeURIComponent(token)}; HttpOnly; SameSite=Strict; Path=/; Max-Age=${maxAge}`
}

export function login(req, res, body) {
  if (tooManyAttempts(req)) {
    res.writeHead(429, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'Terlalu banyak percobaan masuk. Coba lagi dalam 15 menit.' }))
    return
  }
  const username = String(body.username || '').trim().toLowerCase()
  const row = one('SELECT * FROM users WHERE lower(username) = ?', [username])
  if (!row || row.active === 0 || !verifyPassword(String(body.password || ''), row.salt, row.password_hash)) {
    noteAttempt(req)
    res.writeHead(401, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'Username atau kata sandi salah.' }))
    return
  }
  attempts.delete(clientIp(req))
  const token = randomToken()
  sessions.set(token, { userId: row.id, expires: Date.now() + SESSION_MS })
  res.writeHead(200, { 'Content-Type': 'application/json', 'Set-Cookie': sessionCookie(token) })
  res.end(JSON.stringify({ user: publicUser(row) }))
}

export function logout(req, res) {
  const token = cookies(req)[COOKIE]
  if (token) sessions.delete(token)
  res.writeHead(200, { 'Content-Type': 'application/json', 'Set-Cookie': sessionCookie('', 0) })
  res.end(JSON.stringify({ ok: true }))
}

export function me(req, res) {
  const user = currentUser(req)
  res.writeHead(200, { 'Content-Type': 'application/json' })
  res.end(JSON.stringify({ user: publicUser(user) }))
}

export function changePassword(req, res, body) {
  const user = requireAuth(req, res)
  if (!user) return
  if (!verifyPassword(String(body.current || ''), user.salt, user.password_hash)) {
    res.writeHead(400, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'Kata sandi saat ini salah.' }))
    return
  }
  const next = String(body.next || '')
  if (next.length < 8) {
    res.writeHead(400, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify({ error: 'Kata sandi baru minimal 8 karakter.' }))
    return
  }
  const { salt, hash } = hashPassword(next)
  run('UPDATE users SET salt = ?, password_hash = ? WHERE id = ?', [salt, hash, user.id])
  for (const [token, session] of sessions) {
    if (session.userId === user.id) sessions.delete(token)
  }
  res.writeHead(200, { 'Content-Type': 'application/json', 'Set-Cookie': sessionCookie('', 0) })
  res.end(JSON.stringify({ ok: true }))
}

export function invalidateSessions(userId) {
  for (const [token, session] of sessions) {
    if (session.userId === userId) sessions.delete(token)
  }
}

export function listUsers() {
  return all('SELECT id, username, name, role, role_label, initials, terminal, active FROM users ORDER BY id').map((row) => ({
    id: row.id,
    username: row.username,
    name: row.name,
    role: row.role,
    roleLabel: row.role_label,
    initials: row.initials,
    terminal: row.terminal,
    active: row.active !== 0,
  }))
}
