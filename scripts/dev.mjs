// Development launcher: the Spring Boot API and Vite together.
//
// The API process is Maven running backend/ (Spring Boot 3, Java 21). It replaces the old
// `node server/index.js`; server/ is still in the repository and can be run by hand with
// `node server/index.js` while the two backends are being compared, but this script points at
// the Spring one so `npm run dev:full` exercises the backend the frontend will ship against.
//
// Environment passthrough is unchanged: PORT, WARTIN_HOST and WARTIN_DATA_DIR are read by the
// backend itself, and Vite's proxy (vite.config.js) still targets 127.0.0.1:3001.
import { spawn } from 'node:child_process'
import fs from 'node:fs'
import path from 'node:path'

const children = []
const backendDir = path.join(process.cwd(), 'backend')

function start(name, command, args, options = {}) {
  const child = spawn(command, args, {
    stdio: 'inherit',
    shell: false,
    cwd: options.cwd || process.cwd(),
    env: { ...process.env, ...(options.env || {}) },
  })
  child.on('error', (error) => {
    console.error(`[${name}] gagal dijalankan: ${error.message}`)
    process.exitCode = 1
  })
  child.on('exit', (code) => {
    if (code && code !== 0) process.exitCode = code
    for (const other of children) if (other !== child) other.kill()
  })
  children.push(child)
}

if (!fs.existsSync(path.join(backendDir, 'pom.xml'))) {
  console.error('Folder backend/ dengan pom.xml tidak ditemukan. Jalankan dari akar repo.')
  process.exit(1)
}

// Maven is invoked through the wrapper when present, otherwise through `mvn` on PATH.
const wrapper = path.join(backendDir, process.platform === 'win32' ? 'mvnw.cmd' : 'mvnw')
const maven = fs.existsSync(wrapper) ? wrapper : process.platform === 'win32' ? 'mvn.cmd' : 'mvn'

start('api', maven, ['-q', 'spring-boot:run'], { cwd: backendDir })
start('web', process.execPath, ['node_modules/vite/bin/vite.js'])

function shutdown() {
  for (const child of children) child.kill()
  process.exit(0)
}

process.on('SIGINT', shutdown)
process.on('SIGTERM', shutdown)
