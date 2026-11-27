import { openDb } from './db.js'
import { start } from './app.js'

await openDb()
start()
