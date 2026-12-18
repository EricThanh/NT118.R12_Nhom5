const { createHash } = require('node:crypto')
const { check, fields, text } = require('./validation')

function positive(n) {
  check(Number.isSafeInteger(n) && n > 0, 'Mã hoặc số lượng không hợp lệ.')
  return n
}

function routeId(req) {
  check(/^[1-9]\d*$/.test(req.params.id), 'Mã không hợp lệ.')
  return positive(Number(req.params.id))
}

function money(value) {
  check(Number.isSafeInteger(value) && value > 0 && value <= 999999999999999, 'Tổng tiền vượt giới hạn.')
  return value
}

function available(p, user, size, quantity) {
  check(p && p.isActive, (p?.name || 'Sản phẩm') + ' không còn được bán.', 409)
  check(p.sellerId !== user, 'Không thể mua sản phẩm của chính mình.', 403)
  check(p.sizes.split(',').includes(size), 'Cỡ không hợp lệ cho ' + p.name + '.')
  check(quantity <= p.stockQuantity, p.name + ' không đủ hàng, còn ' + p.stockQuantity + ' sản phẩm.', 409)
}

module.exports = function purchases(app, db, authorize) {
  app.use(['/cart','/checkout','/orders','/me/vouchers'], (req,res,next) => {
    if (req.userId) return next()
    authorize(req,res,next)
  })

  function write(fn, status = 200) {
    const tx = db.transaction(fn)
    return (req,res) => res.status(status).json(tx.immediate(req.userId, req.body, req))
  }

  const cart = db.prepare(`SELECT c.id,c.productId,c.quantity,c.size,p.name,p.categoryName,p.imageUrl,p.sizes,
    p.price,p.isActive,p.stockQuantity,p.sellerId,u.shopName FROM CartItems c
    JOIN Products p ON p.id=c.productId JOIN Users u ON u.id=p.sellerId
    WHERE c.userId=? ORDER BY p.sellerId,c.id`)
  const product = db.prepare('SELECT * FROM Products WHERE id=?')
  const otherQty = db.prepare('SELECT COALESCE(SUM(quantity),0) n FROM CartItems WHERE userId=? AND productId=? AND id<>?')
  const upsert = db.prepare(`INSERT INTO CartItems(userId,productId,size,quantity) VALUES(?,?,?,?)
    ON CONFLICT(userId,productId,size) DO UPDATE SET quantity=CartItems.quantity+excluded.quantity`)
  const remove = db.prepare('DELETE FROM CartItems WHERE userId=? AND id=?')

  function add(user, item) {
    fields(item,['productId','size','quantity'])
    const id = positive(item.productId)
    const size = text(item.size,'Cỡ',20)
    const qty = positive(item.quantity)
    const p = product.get(id)
    available(p,user,size,otherQty.get(user,id,0).n + qty)
    upsert.run(user,id,size,qty)
  }

  app.get('/cart', (req,res) => res.json(cart.all(req.userId)))
  app.post('/cart', write((user,body) => {
    add(user,body)
    return cart.all(user)
  },201))
  app.post('/cart/batch',write((user,body) => {
    fields(body,['items'])
    check(Array.isArray(body.items) && body.items.length > 0, 'Chưa chọn sản phẩm.')
    for (const item of body.items) add(user,item)
    return cart.all(user)
  },201))
  app.patch('/cart/:id',write((user,body,req) => {
    fields(body,['quantity'])
    const id = routeId(req)
    const row = db.prepare('SELECT * FROM CartItems WHERE id=? AND userId=?').get(id,user)
    check(row,'Không tìm thấy dòng giỏ hàng.',404)
    const qty = positive(body.quantity)
    available(product.get(row.productId),user,row.size,otherQty.get(user,row.productId,id).n + qty)
    db.prepare('UPDATE CartItems SET quantity=? WHERE id=? AND userId=?').run(qty,id,user)
    return cart.all(user)
  }))
  app.delete('/cart/:id',write((user,body,req) => {
    check(remove.run(user,routeId(req)).changes,'Không tìm thấy dòng giỏ hàng.',404)
    return cart.all(user)
  }))

  app.get('/me/vouchers',(req,res) => {
    res.json(db.prepare(`SELECT v.*,u.shopName,s.savedAt FROM SavedVouchers s JOIN Vouchers v ON v.id=s.voucherId
      JOIN Users u ON v.sellerId=u.id WHERE s.userId=? ORDER BY s.savedAt DESC`).all(req.userId))
  })

  const voucher = db.prepare('SELECT * FROM Vouchers WHERE code=? COLLATE NOCASE')
  const save = db.prepare('INSERT INTO SavedVouchers(userId,voucherId,savedAt) VALUES(?,?,?) ON CONFLICT(userId,voucherId) DO NOTHING')
  const address = db.prepare('SELECT * FROM Addresses WHERE userId=? AND id=?')
  const defaultAddress = db.prepare('SELECT * FROM Addresses WHERE userId=? AND isDefault=1')

  function quote(user,body,placing) {
    fields(body,placing ? ['cartItemIds','voucherCodes','addressId','paymentMethod','quoteHash'] :
      ['cartItemIds','voucherCodes','addressId'])
    const ids = body.cartItemIds
    check(Array.isArray(ids) && ids.length > 0,'Chưa chọn sản phẩm.')
    const selected = new Set(ids.map(positive))
    check(selected.size === ids.length,'Dòng giỏ hàng bị trùng.')
    const rows = cart.all(user).filter(row => selected.has(row.id))
    check(rows.length === ids.length,'Giỏ hàng đã thay đổi. Hãy kiểm tra lại.',409)
    const destination = placing || body.addressId !== undefined ? address.get(user,positive(body.addressId)) : defaultAddress.get(user)
    if (placing || body.addressId !== undefined) check(destination,'Không tìm thấy địa chỉ của bạn.',404)
    const groups = new Map()
    const quantities = new Map()
    for (const row of rows) {
      const quantity = (quantities.get(row.productId) || 0) + row.quantity
      available(row,user,row.size,quantity)
      quantities.set(row.productId,quantity)
      if (!groups.has(row.sellerId)) groups.set(row.sellerId,{
        sellerId:row.sellerId,shopName:row.shopName,items:[],subtotal:0,discount:0,voucherId:null,code:null
      })
      const group = groups.get(row.sellerId)
      group.items.push(row)
      group.subtotal = money(group.subtotal + row.price * row.quantity)
    }
    const codes = body.voucherCodes === undefined ? [] : body.voucherCodes
    check(Array.isArray(codes) && codes.length <= groups.size,'Mỗi cửa hàng chỉ được sử dụng một mã.')
    const now = new Date().toISOString()
    for (const input of codes) {
      const v = voucher.get(text(input,'Mã giảm giá',64))
      check(v && v.isActive && Date.parse(v.expiresAt) > Date.parse(now),'Mã giảm giá không hợp lệ hoặc đã hết hạn.',409)
      const group = groups.get(v.sellerId)
      check(group,'Mã giảm giá không thuộc cửa hàng đã chọn.',409)
      check(!group.voucherId,'Mỗi cửa hàng chỉ được sử dụng một mã.',409)
      check(group.subtotal >= v.minOrderAmount && v.discountAmount < group.subtotal,
        'Đơn của ' + group.shopName + ' chưa đủ điều kiện dùng mã ' + v.code + '.',409)
      group.voucherId = v.id
      group.code = v.code
      group.discount = v.discountAmount
      save.run(user,v.id,now)
    }
    const shops = [...groups.values()]
    let totalAmount = 0
    for (const group of shops) {
      group.totalAmount = money(group.subtotal - group.discount)
      totalAmount = money(totalAmount + group.totalAmount)
    }
    const snapshot = shops.map(g => [g.sellerId,g.voucherId,g.discount,g.items.map(i => [i.id,i.quantity,i.price,i.name,i.size])])
    const quoteHash = createHash('sha256').update(JSON.stringify([destination,snapshot])).digest('hex')
    return {address:destination || null,shops,totalAmount,quoteHash}
  }

  app.post('/checkout/preview',write((user,body) => quote(user,body,false)))

  const create = db.prepare(`INSERT INTO Orders(buyerId,sellerId,addressId,voucherId,totalAmount,paymentMethod,createdAt)
    VALUES(?,?,?,?,?,?,?)`)
  const line = db.prepare('INSERT INTO OrderItems(orderId,productId,productName,quantity,unitPrice,size) VALUES(?,?,?,?,?,?)')
  const deduct = db.prepare('UPDATE Products SET stockQuantity=stockQuantity-? WHERE id=? AND stockQuantity>=? AND isActive=1')
  const notify = db.prepare(`INSERT INTO Notifications(userId,senderSellerId,type,title,content,orderId,createdAt)
    VALUES(?,?,'ORDER_STATUS',?,?,?,?)`)
  const order = db.prepare(`SELECT o.*,u.shopName,a.recipientName,a.recipientPhone,a.addressText,v.code,
    COALESCE(v.discountAmount,0) discount FROM Orders o JOIN Users u ON o.sellerId=u.id
    JOIN Addresses a ON a.id=o.addressId LEFT JOIN Vouchers v ON v.id=o.voucherId WHERE o.buyerId=? AND o.id=?`)
  const lines = db.prepare(`SELECT i.id,i.productId,i.reviewRating,i.reviewText,i.reviewedAt,i.productName AS name,i.unitPrice AS price,i.size,i.quantity,p.imageUrl,p.categoryName
    FROM OrderItems i JOIN Products p ON p.id=i.productId WHERE i.orderId=? ORDER BY i.id`)

  function details(user,id) {
    const data = order.get(user,id)
    check(data,'Không tìm thấy đơn hàng.',404)
    const paid = data.status === 'COMPLETED' || (data.paymentMethod === 'ONLINE_DEMO' && ['CONFIRMED','SHIPPING'].includes(data.status))
    return {...data,paid,items:lines.all(id)}
  }

  app.post('/orders',write((user,body) => {
    const bill = quote(user,body,true)
    check(['COD','ONLINE_DEMO'].includes(body.paymentMethod),'Phương thức thanh toán không hợp lệ.')
    check(body.quoteHash === undefined || body.quoteHash === bill.quoteHash,'Thông tin đặt hàng đã thay đổi. Hãy kiểm tra lại.',409)
    const now = new Date().toISOString()
    return bill.shops.map(shop => {
      const id = create.run(user,shop.sellerId,bill.address.id,shop.voucherId,shop.totalAmount,body.paymentMethod,now).lastInsertRowid
      for (const row of shop.items) {
        line.run(id,row.productId,row.name,row.quantity,row.price,row.size)
        check(deduct.run(row.quantity,row.productId,row.quantity).changes,row.name + ' không đủ hàng.',409)
        check(remove.run(user,row.id).changes,'Giỏ hàng đã thay đổi.',409)
      }
      notify.run(shop.sellerId,null,'Đơn hàng mới','Bạn có đơn hàng mới #' + id,id,now)
      return details(user,id)
    })
  },201))

  app.get('/orders',(req,res) => {
    const ids = db.prepare('SELECT id FROM Orders WHERE buyerId=? ORDER BY createdAt DESC,id DESC').all(req.userId)
    res.json(ids.map(row => details(req.userId,row.id)))
  })
  app.get('/orders/:id',(req,res) => res.json(details(req.userId,routeId(req))))
  app.post('/orders/:id/pay',write((user,body,req) => {
    fields(body,['success'])
    check(typeof body.success === 'boolean','Kết quả thanh toán không hợp lệ.')
    const id = routeId(req)
    const data = details(user,id)
    check(data.paymentMethod === 'ONLINE_DEMO' && data.status === 'PENDING','Đơn không thể thanh toán mô phỏng.',409)
    if (body.success) {
      db.prepare("UPDATE Orders SET status='CONFIRMED' WHERE id=? AND buyerId=? AND status='PENDING'").run(id,user)
      notify.run(user,data.sellerId,'Thanh toán thành công','Đơn #' + id + ' đã được xác nhận.',id,new Date().toISOString())
    }
    return details(user,id)
  }))
}
