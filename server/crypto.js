import { randomBytes, scryptSync, timingSafeEqual } from 'node:crypto'

export function hashPassword(password, salt = randomBytes(16).toString('hex')) {
  return { salt, hash: scryptSync(String(password), salt, 64).toString('hex') }
}

export function verifyPassword(password, salt, hash) {
  const actual = scryptSync(String(password), salt, 64)
  const expected = Buffer.from(hash, 'hex')
  return expected.length === actual.length && timingSafeEqual(actual, expected)
}

export function randomToken() {
  return randomBytes(32).toString('hex')
}
