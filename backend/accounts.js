const bcrypt = require('bcryptjs')
const { fields, check, text, email, phone, image } = require('./validation')
const { sessions } = require('./token')

module.exports = function accounts(app, db) {
  const { login, authorize, logout } = sessions(db)
  const profile = db.prepare('SELECT id, fullName, email, phone, avatarUrl, shopName, shopDescription, shopLogoUrl, createdAt FROM Users WHERE id=?')
  const dummy = bcrypt.hashSync('invalid', 10)

  for (const registering of [true, false]) {
    app.post(registering ? '/auth/register' : '/auth/login', async (req, res) => {
      const data = req.body
      fields(data, registering ? ['email','password','fullName','phone'] : ['email','password'])
      const mail = email(data.email)
      const password = data.password
      check(typeof password === 'string' && password.trim().length >= 6 && Buffer.byteLength(password) <= 72,
        'Mật khẩu cần ít nhất 6 ký tự và tối đa 72 byte.')
      let id
      if (registering) {
        const name = text(data.fullName, 'Họ tên', 100)
        const number = phone(data.phone, true)
        const hash = await bcrypt.hash(password, 10)
        id = db.prepare('INSERT INTO Users(fullName,email,phone,passwordHash,createdAt) VALUES(?,?,?,?,?)')
          .run(name, mail, number, hash, new Date().toISOString()).lastInsertRowid
      } else {
        const user = db.prepare('SELECT id,passwordHash FROM Users WHERE email=?').get(mail)
        const valid = await bcrypt.compare(password, user?.passwordHash || dummy)
        check(user && valid, 'Email hoặc mật khẩu không đúng.', 401)
        id = user.id
      }
      res.status(registering ? 201 : 200).json({ token: login(id), user: profile.get(id) })
    })
  }

  app.post('/auth/logout', authorize, logout)
  app.use(['/me','/addresses'], authorize)
  app.get('/me', (req, res) => res.json(profile.get(req.userId)))
  app.patch('/me', (req, res) => {
    fields(req.body, ['fullName','email','phone','avatarUrl'])
    const user = { ...profile.get(req.userId), ...req.body }
    db.prepare('UPDATE Users SET fullName=?,email=?,phone=?,avatarUrl=? WHERE id=?')
      .run(text(user.fullName, 'Họ tên', 100), email(user.email), phone(user.phone, true), image(user.avatarUrl), req.userId)
    res.json(profile.get(req.userId))
  })
  app.post('/me/shop', (req, res) => {
    fields(req.body, ['shopName','shopDescription','shopLogoUrl'])
    const name = text(req.body.shopName, 'Tên cửa hàng', 100)
    const description = text(req.body.shopDescription, 'Mô tả', 1000, true)
    const logo = image(req.body.shopLogoUrl)
    const result = db.prepare('UPDATE Users SET shopName=?,shopDescription=?,shopLogoUrl=? WHERE id=? AND shopName IS NULL')
      .run(name, description, logo, req.userId)
    check(result.changes, 'Tài khoản đã mở cửa hàng.', 409)
    res.status(201).json(profile.get(req.userId))
  })
  require('./addresses')(app, db)
  require('./catalog')(app, db, authorize)
  require('./purchases')(app, db, authorize)
  require('./seller')(app, db, authorize)
  require('./feedback')(app, db, authorize)
}
