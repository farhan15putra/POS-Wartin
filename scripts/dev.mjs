import { spawn } from 'node:child_process'

const children = []

function start(name, command, args) {
  const child = spawn(command, args, {
    stdio: 'inherit',
    shell: false,
    cwd: process.cwd(),
  })
  child.on('exit', (code) => {
    if (code && code !== 0) process.exitCode = code
    for (const other of children) if (other !== child) other.kill()
  })
  children.push(child)
}

start('api', process.execPath, ['server/index.js'])
start('web', process.execPath, ['node_modules/vite/bin/vite.js'])

function shutdown() {
  for (const child of children) child.kill()
  process.exit(0)
}

process.on('SIGINT', shutdown)
process.on('SIGTERM', shutdown)
