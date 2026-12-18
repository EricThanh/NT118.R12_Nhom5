const { file, port } = require('./config')
const db = require('./database')(file)
const app = require('./app')(db)
const server = app.listen(port, '127.0.0.1', () => console.log('Máy chủ đang chạy tại http://127.0.0.1:' + port + '/health'))
server.on('error', error => {
  db.close()
  console.error(error.code === 'EADDRINUSE' ? 'Cổng đang được sử dụng.' : error.message)
  process.exitCode = 1
})
