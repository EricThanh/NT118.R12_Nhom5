const jwt = require('jsonwebtoken')
const { randomUUID } = require('node:crypto')
const fs = require('node:fs')
const { secret } = require('./config')

function issue(userId) {
  if (!Number.isSafeInteger(userId) || userId < 1) throw new Error('Mã người dùng không hợp lệ')
  return jwt.sign({}, secret, { subject: String(userId), jwtid: randomUUID(), expiresIn: '7d', algorithm: 'HS256' })
}

function sessions(db) {
  const file = db.name + '.sessions'
  const active = new Map(fs.existsSync(file) ? JSON.parse(fs.readFileSync(file, 'utf8')) : [])
  function persist() {
    const now = Date.now() / 1000
    for (const [id, exp] of active) if (exp <= now) active.delete(id)
    fs.writeFileSync(file + '.tmp', JSON.stringify([...active]), { mode: 0o600 })
    fs.renameSync(file + '.tmp', file)
  }
  function login(userId) {
    const token = issue(userId)
    const { jti, exp } = jwt.decode(token)
    active.set(jti, exp)
    persist()
    return token
  }
  function authorize(req, res, next) {
    const deny = () => res.status(401).json({ message: 'Vui lòng đăng nhập lại.' })
    let payload
    try {
      const match = /^Bearer (\S+)$/i.exec(req.get('Authorization') || '')
      payload = jwt.verify(match?.[1], secret, { algorithms: ['HS256'] })
    } catch {
      return deny()
    }
    req.userId = Number(payload.sub)
    req.sessionId = payload.jti
    if (!active.has(payload.jti) || !Number.isSafeInteger(req.userId) ||
        !db.prepare('SELECT id FROM Users WHERE id=?').get(req.userId)) return deny()
    next()
  }
  function logout(req, res) {
    active.delete(req.sessionId)
    persist()
    res.json({ message: 'Đã đăng xuất.' })
  }
  return { login, authorize, logout }
}

module.exports = { issue, sessions }
