const fs = require('node:fs')
const path = require('node:path')
const crypto = require('node:crypto')
const run = process.argv[2]
if (!/^[a-f0-9]{32}$/.test(run)) throw new Error('Mã kiểm thử không hợp lệ.')
process.env.JWT_SECRET = crypto.randomBytes(48).toString('hex')
const dir = path.join(__dirname,'data','verify-'+run)
fs.mkdirSync(path.dirname(dir),{recursive:true})
fs.mkdirSync(dir)
const db = require('./database')(path.join(dir,'test.sqlite'))
const server = require('./app')(db).listen(0,'127.0.0.1',() => {
  fs.writeFileSync(path.join(dir,'port'),String(server.address().port))
})
function close() {
  clearInterval(watch)
  server.close(() => {
    db.close()
    fs.rmSync(dir,{recursive:true,force:true,maxRetries:4})
  })
}
const watch = setInterval(() => {
  if (fs.existsSync(path.join(dir,'stop'))) close()
},250)
setTimeout(close,1800000).unref()
