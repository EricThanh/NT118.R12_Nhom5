const { check, fields, text } = require('./validation')

function number(value, max = Number.MAX_SAFE_INTEGER) {
  check(typeof value==='string' && /^[1-9]\d*$/.test(value) && Number(value)<=max,'Tham số không hợp lệ.')
  return Number(value)
}

module.exports = function feedback(app,db,authorize) {
  const purchase = db.prepare(`SELECT o.status FROM OrderItems i JOIN Orders o ON o.id=i.orderId
    WHERE i.id=? AND o.buyerId=?`)
  const review = db.transaction((user,id,body) => {
    fields(body,['reviewRating','reviewText'])
    const row = purchase.get(id,user)
    check(row,'Không tìm thấy mặt hàng trong đơn của bạn.',404)
    check(row.status==='COMPLETED','Chỉ có thể đánh giá đơn đã hoàn thành.',409)
    const rating = body.reviewRating
    check(Number.isInteger(rating) && rating>=1 && rating<=5,'Vui lòng chọn từ 1 đến 5 sao.')
    const content = text(body.reviewText,'Nhận xét',1000,true)
    const now = new Date().toISOString()
    db.prepare('UPDATE OrderItems SET reviewRating=?,reviewText=?,reviewedAt=? WHERE id=?')
      .run(rating,content,now,id)
    return {id,reviewRating:rating,reviewText:content,reviewedAt:now}
  })
  app.put('/order-items/:id/review',authorize,(req,res) =>
    res.json(review.immediate(req.userId,number(req.params.id),req.body)))

  const unread = db.prepare('SELECT COUNT(*) unread FROM Notifications WHERE userId=? AND readAt IS NULL')
  const list = db.prepare(`SELECT n.id,n.type,n.title,n.content,n.createdAt,n.readAt,n.orderId,n.senderSellerId,
    u.shopName,CASE WHEN o.sellerId=n.userId THEN 'seller' WHEN o.buyerId=n.userId THEN 'buyer' END AS orderRole
    FROM Notifications n LEFT JOIN Users u ON u.id=n.senderSellerId LEFT JOIN Orders o ON o.id=n.orderId
    WHERE n.userId=? ORDER BY n.createdAt DESC,n.id DESC LIMIT ? OFFSET ?`)

  app.use('/notifications',authorize)
  app.get('/notifications/unread-count',(req,res) => res.json(unread.get(req.userId)))
  app.get('/notifications',(req,res) => {
    const page = number(req.query.page ?? '1',1000000)
    const limit = number(req.query.limit ?? '15',50)
    const items = list.all(req.userId,limit+1,(page-1)*limit)
    res.json({...unread.get(req.userId),page,hasMore:items.length>limit,items:items.slice(0,limit)})
  })
  const mark = db.transaction((user,id) => {
    const now = new Date().toISOString()
    if (id===null) {
      db.prepare('UPDATE Notifications SET readAt=? WHERE userId=? AND readAt IS NULL').run(now,user)
    } else {
      const result = db.prepare('UPDATE Notifications SET readAt=COALESCE(readAt,?) WHERE userId=? AND id=?').run(now,user,id)
      check(result.changes===1,'Không tìm thấy thông báo.',404)
    }
    return unread.get(user)
  })
  app.patch('/notifications/read-all',(req,res) => res.json(mark.immediate(req.userId,null)))
  app.patch('/notifications/:id/read',(req,res) => res.json(mark.immediate(req.userId,number(req.params.id))))
}
