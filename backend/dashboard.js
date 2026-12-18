const { check } = require('./validation')

const day = 86400000
const offset = 7*3600000
const iso = value => new Date(value).toISOString()

module.exports = function dashboard(router,db) {
  const income = db.prepare(`SELECT substr(datetime(completedAt,'+7 hours'),1,10) date,SUM(totalAmount) amount
    FROM Orders WHERE sellerId=? AND status='COMPLETED' AND completedAt>=? AND completedAt<? GROUP BY date`)
  const top = db.prepare(`SELECT p.id,p.name,p.price,p.stockQuantity,p.categoryName,p.imageUrl,
    SUM(i.quantity) sold,SUM(i.quantity*i.unitPrice) gross
    FROM Orders o JOIN OrderItems i ON i.orderId=o.id JOIN Products p ON p.id=i.productId
    WHERE o.sellerId=? AND o.status='COMPLETED' AND o.completedAt>=? AND o.completedAt<?
    GROUP BY p.id ORDER BY sold DESC,gross DESC,p.id LIMIT 2`)
  const counts = db.prepare(`SELECT
    (SELECT COUNT(*) FROM Orders WHERE sellerId=@seller AND status='PENDING') pending,
    (SELECT COUNT(*) FROM Orders WHERE sellerId=@seller AND status='CONFIRMED') confirmed,
    (SELECT COUNT(*) FROM Orders WHERE sellerId=@seller AND createdAt>=@start AND createdAt<@end) weekOrders,
    (SELECT COUNT(*) FROM Products WHERE sellerId=@seller AND isActive=1 AND stockQuantity=0) outOfStock`)
  router.get('/dashboard',(req,res) => {
    const week = req.query.week ?? '0'
    check(typeof week==='string' && /^(0|-[1-9]\d?)$/.test(week),'Tuần không hợp lệ.')
    const today = Math.floor((Date.now()+offset)/day)*day-offset
    const monday = today-((new Date(today+offset).getUTCDay()+6)%7)*day+Number(week)*7*day
    const start = iso(monday)
    const end = iso(monday+7*day)
    const seller = req.userId
    const amounts = new Map(income.all(seller,start,end).map(r=>[r.date,r.amount]))
    const days = Array.from({length:7},(_,index) => {
      const date = iso(monday+index*day+offset).slice(0,10)
      return {date,amount:amounts.get(date) || 0}
    })
    const todayRevenue = db.prepare(`SELECT COALESCE(SUM(totalAmount),0) n FROM Orders
      WHERE sellerId=? AND status='COMPLETED' AND completedAt>=? AND completedAt<?`).get(seller,iso(today),iso(today+day)).n
    res.json({...req.shop,...counts.get({seller,start,end}),days,todayRevenue,
      revenue:days.reduce((sum,d)=>sum+d.amount,0),best:top.all(seller,start,end),
      lifetimeBest:top.all(seller,'0001-01-01','9999-12-31')})
  })
}
