const fs = require('node:fs')
const path = require('node:path')
const Database = require('better-sqlite3')
const seed = require('./seed')

function openDatabase(file) {
  fs.mkdirSync(path.dirname(file), { recursive: true })
  const db = new Database(file)
  try {
    db.pragma('foreign_keys = ON')
    db.function('unaccent', { deterministic: true }, value =>
      value == null ? null : String(value).normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replace(/đ/g, 'd'))
    db.transaction(() => {
      const version = db.pragma('user_version', { simple: true })
      if (version > 1) throw new Error('Phiên bản dữ liệu mới hơn máy chủ')
      if (!version) {
        db.exec(fs.readFileSync(path.join(__dirname, '001.sql'), 'utf8'))
        db.pragma('user_version = 1')
      }
      seed(db)
    }).immediate()
    return db
  } catch (error) {
    db.close()
    throw error
  }
}

module.exports = openDatabase
