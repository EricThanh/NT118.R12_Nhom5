const express = require('express')

module.exports = function createApp(db) {
  const app = express()
  app.locals.db = db
  app.disable('x-powered-by')
  app.use(express.json({ limit: '64kb' }))
  require('./accounts')(app, db)
  app.get('/health', (req, res) => {
    try {
      db.prepare('SELECT id FROM Users LIMIT 1').get()
      res.json({ status: 'ok', schemaVersion: db.pragma('user_version', { simple: true }) })
    } catch {
      res.status(503).json({ message: 'Cơ sở dữ liệu chưa sẵn sàng.' })
    }
  })
  app.all('/health', (req, res) => res.set('Allow', 'GET, HEAD').status(405).json({ message: 'Phương thức không được hỗ trợ.' }))
  app.use((req, res) => res.status(404).json({ message: 'Không tìm thấy đường dẫn.' }))
  app.use((err, req, res, next) => {
    if (err instanceof require('./validation').InputError) return res.status(err.status).json({ message: err.message })
    if (err.code === 'SQLITE_CONSTRAINT_UNIQUE' && err.message.includes('Users.email'))
      return res.status(409).json({ message: 'Email đã được sử dụng.' })
    const code = err.status >= 400 && err.status < 500 ? err.status : 500
    res.status(code).json({ message: code === 500 ? 'Lỗi máy chủ.' : 'Dữ liệu gửi lên không hợp lệ.' })
  })
  return app
}
