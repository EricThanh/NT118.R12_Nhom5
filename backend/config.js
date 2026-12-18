const path = require('node:path')
const crypto = require('node:crypto')
const fs = require('node:fs')
require('dotenv').config({ path: path.join(__dirname, '.env'), quiet: true })

const port = Number(process.env.PORT || 3000)
const name = process.env.DB_NAME || 'shop.sqlite'
if (!/^[a-zA-Z0-9_-]+\.sqlite$/.test(name) || !Number.isInteger(port) || port < 1 || port > 65535)
  throw new Error('Cấu hình cổng hoặc tên tệp SQLite không hợp lệ')
const dir = path.join(__dirname, 'data')
fs.mkdirSync(dir, { recursive: true })
let secret = process.env.JWT_SECRET
if (!secret && (process.env.NODE_ENV || 'development') === 'development') {
  const key = path.join(dir, '.dev-key')
  if (!fs.existsSync(key)) fs.writeFileSync(key, crypto.randomBytes(48).toString('hex'), { flag: 'wx', mode: 0o600 })
  secret = fs.readFileSync(key, 'utf8')
}
if (!secret || secret.length < 32) throw new Error('Khóa JWT cần ít nhất 32 ký tự')
module.exports = { port, secret, file: path.join(dir, name) }
