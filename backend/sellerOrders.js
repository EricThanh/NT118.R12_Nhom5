const { fields, check } = require('./validation')

module.exports = function sellerOrders(router,db,write,owned) {
  const order = db.prepare(`SELECT o.*,a.recipientName,a.recipientPhone,a.addressText,u.fullName buyerName,
    v.code,COALESCE(v.discountAmount,0) discount
    FROM Orders o JOIN Addresses a ON a.id=o.addressId JOIN Users u ON u.id=o.buyerId
    LEFT JOIN Vouchers v ON v.id=o.voucherId WHERE o.sellerId=? AND o.id=?`)
  const lines = db.prepare(`SELECT i.id,i.productId,i.productName name,i.unitPrice price,i.size,i.quantity,p.imageUrl,p.categoryName
    FROM OrderItems i JOIN Products p ON p.id=i.productId WHERE i.orderId=? ORDER BY i.id`)
  const labels = {CONFIRMED:'đã được xác nhận',SHIPPING:'đang giao',COMPLETED:'đã hoàn thành',CANCELLED:'đã bị hủy'}
  const next = {PENDING:'CONFIRMED',CONFIRMED:'SHIPPING',SHIPPING:'COMPLETED'}
  function details(seller,id) {
    const o = owned(order.get(seller,id))
    const paid = o.status==='COMPLETED' || (o.paymentMethod==='ONLINE_DEMO' && ['CONFIRMED','SHIPPING'].includes(o.status))
    const canCancel = !paid && ['PENDING','CONFIRMED'].includes(o.status)
    const awaiting = o.paymentMethod==='ONLINE_DEMO' && o.status==='PENDING'
    return {...o,paid,canCancel,nextStatus:awaiting ? null : next[o.status] || null,items:lines.all(id)}
  }
  router.get('/orders',(req,res) => {
    const status = req.query.status ?? ''
    check(['','PENDING','CONFIRMED','SHIPPING','COMPLETED','CANCELLED'].includes(status),'Trạng thái không hợp lệ.')
    const ids = db.prepare("SELECT id FROM Orders WHERE sellerId=? AND (?='' OR status=?) ORDER BY createdAt DESC,id DESC")
      .all(req.userId,status,status)
    res.json(ids.map(row=>details(req.userId,row.id)))
  })
  router.get('/orders/:id',(req,res) => res.json(details(req.userId,req.target)))
  router.patch('/orders/:id/status',write((seller,id,body) => {
    fields(body,['status'])
    const status = body.status
    check(typeof status==='string' && Object.hasOwn(labels,status),'Trạng thái không hợp lệ.')
    const current = details(seller,id)
    const cancelling = status==='CANCELLED'
    check(cancelling ? current.canCancel : current.nextStatus===status,
      cancelling ? 'Đơn không còn được phép hủy.' : 'Không thể chuyển đơn sang trạng thái này.',409)
    const now = new Date().toISOString()
    const updated = db.prepare('UPDATE Orders SET status=?,completedAt=? WHERE sellerId=? AND id=? AND status=?')
      .run(status,status==='COMPLETED' ? now : null,seller,id,current.status)
    check(updated.changes===1,'Trạng thái đơn đã thay đổi.',409)
    if (cancelling) {
      const restore = db.prepare('UPDATE Products SET stockQuantity=stockQuantity+? WHERE sellerId=? AND id=?')
      for (const line of current.items)
        check(restore.run(line.quantity,seller,line.productId).changes===1,'Không thể hoàn tồn kho.',409)
    }
    db.prepare(`INSERT INTO Notifications(userId,senderSellerId,type,title,content,orderId,createdAt)
      VALUES(?,?,'ORDER_STATUS',?,?,?,?)`).run(current.buyerId,seller,'Cập nhật đơn hàng','Đơn #'+id+' '+labels[status]+'.',id,now)
    return details(seller,id)
  }))
}
