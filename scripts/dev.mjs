import { spawn } from 'node:child_process'

const isWindows = process.platform === 'win32'
const children = []

function start(name, command, args) {
  const child = spawn(command, args, {
    stdio: 'inherit',
    shell: isWindows,
    cwd: process.cwd(),
  })
  child.on('exit', (code) => {
    if (code && code !== 0) process.exitCode = code
    for (const other of children) if (other !== child) other.kill()
  })
  children.push(child)
}

start('api', process.execPath, ['server/index.js'])
start('web', isWindows ? 'npx.cmd' : 'npx', ['vite'])

function shutdown() {
  for (const child of children) child.kill()
  process.exit(0)
}

process.on('SIGINT', shutdown)
process.on('SIGTERM', shutdown)
