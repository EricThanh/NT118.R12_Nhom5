const { fields, check, text, phone } = require('./validation')

module.exports = function addresses(app, db) {
  const find = db.prepare('SELECT * FROM Addresses WHERE id=? AND userId=?')
  const used = db.prepare('SELECT 1 FROM Orders WHERE addressId=? LIMIT 1')
  const clear = db.prepare('UPDATE Addresses SET isDefault=0 WHERE userId=? AND isDefault=1')
  const mark = db.prepare('UPDATE Addresses SET isDefault=1 WHERE id=? AND userId=?')
  const add = db.prepare('INSERT INTO Addresses(userId,recipientName,recipientPhone,addressText,isDefault) VALUES(?,?,?,?,?)')
  const first = db.prepare('SELECT id FROM Addresses WHERE userId=? ORDER BY id DESC LIMIT 1')

  function write(fn) {
    const transaction = db.transaction(req => {
      const user = req.userId
      let current
      if (req.params.id !== undefined) {
        check(/^[1-9]\d*$/.test(req.params.id) && Number.isSafeInteger(Number(req.params.id)), 'Mã địa chỉ không hợp lệ.')
        current = find.get(Number(req.params.id), user)
        check(current, 'Không tìm thấy địa chỉ.', 404)
      }
      return fn(user, current, req.body)
    })
    return (req, res) => {
      const [status, body] = transaction.immediate(req)
      res.status(status).json(body)
    }
  }

  app.get('/addresses', (req, res) => {
    const rows = db.prepare('SELECT a.*, EXISTS(SELECT 1 FROM Orders WHERE addressId=a.id) AS inUse FROM Addresses a WHERE userId=? ORDER BY isDefault DESC,id DESC').all(req.userId)
    res.json(rows)
  })

  const save = write((user, current, body) => {
    fields(body, ['recipientName','recipientPhone','addressText','isDefault'])
    check(body.isDefault === undefined || [0,1,true,false].includes(body.isDefault), 'Giá trị mặc định không hợp lệ.')
    const data = { ...current, ...body }
    const name = text(data.recipientName, 'Tên người nhận', 100)
    const number = phone(data.recipientPhone)
    const address = text(data.addressText, 'Địa chỉ', 500)
    const copy = current && used.get(current.id) &&
      (name !== current.recipientName || number !== current.recipientPhone || address !== current.addressText)
    const makeDefault = copy || data.isDefault || !first.get(user)
    if (makeDefault) clear.run(user)
    if (!current || copy) {
      const id = add.run(user, name, number, address, makeDefault ? 1 : 0).lastInsertRowid
      return [201, find.get(id, user)]
    }
    if (!used.get(current.id)) {
      db.prepare('UPDATE Addresses SET recipientName=?, recipientPhone=?, addressText=? WHERE id=? AND userId=?')
        .run(name, number, address, current.id, user)
    }
    if (makeDefault) mark.run(current.id, user)
    return [200, find.get(current.id, user)]
  })
  app.post('/addresses', save)
  app.patch('/addresses/:id', save)
  app.patch('/addresses/:id/default', write((user, current) => {
    clear.run(user)
    mark.run(current.id, user)
    return [200, find.get(current.id, user)]
  }))
  app.delete('/addresses/:id', write((user, current) => {
    check(!used.get(current.id), 'Địa chỉ đã có đơn hàng nên không thể xóa.', 409)
    db.prepare('DELETE FROM Addresses WHERE id=? AND userId=?').run(current.id, user)
    const next = first.get(user)
    if (current.isDefault && next) mark.run(next.id, user)
    return [200, { message: 'Đã xóa địa chỉ.' }]
  }))
}
