const express = require('express')
const { check, fields, text, image } = require('./validation')
const { categories } = require('./catalog')

function integer(value, min, label, max = 999999999999999) {
  check(Number.isSafeInteger(value) && value >= min && value <= max, label + ' không hợp lệ.')
  return value
}

function active(value) {
  check([true,false,0,1].includes(value),'Trạng thái bật/tắt không hợp lệ.')
  return Number(value)
}

function owned(row) {
  check(row,'Không tìm thấy dữ liệu của cửa hàng.',404)
  return row
}

module.exports = function seller(app,db,authorize) {
  const router = express.Router()
  const shop = db.prepare("SELECT id,shopName,shopLogoUrl FROM Users WHERE id=? AND length(trim(shopName))>0")
  app.use('/seller',authorize,(req,res,next) => {
    req.shop = shop.get(req.userId)
    check(req.shop,'Bạn cần mở cửa hàng trước.',403)
    next()
  },router)
  router.param('id',(req,res,next,id) => {
    check(/^[1-9]\d*$/.test(id) && Number.isSafeInteger(+id),'Mã không hợp lệ.')
    req.target = +id
    next()
  })
  function write(fn) {
    const tx = db.transaction(fn)
    return (req,res) => res.status(req.method==='POST' ? 201 : 200).json(tx.immediate(req.userId,req.target,req.body))
  }

  const one = db.prepare(`SELECT p.*,EXISTS(SELECT 1 FROM OrderItems i WHERE i.productId=p.id) AS ordered
    FROM Products p WHERE sellerId=? AND id=?`)
  router.get('/products',(req,res) => {
    const {status='all'} = req.query
    check(['all','active','out','hidden'].includes(status),'Bộ lọc sản phẩm không hợp lệ.')
    res.json(db.prepare(`SELECT p.*,EXISTS(SELECT 1 FROM OrderItems i WHERE i.productId=p.id) AS ordered
      FROM Products p WHERE p.sellerId=@seller AND (@status='all' OR
        (@status='active' AND isActive=1 AND stockQuantity>0) OR
        (@status='out' AND isActive=1 AND stockQuantity=0) OR (@status='hidden' AND isActive=0))
      ORDER BY createdAt DESC,id DESC`).all({seller:req.userId,status}))
  })
  router.get('/products/:id',(req,res) => res.json(owned(one.get(req.userId,req.target))))
  const saveProduct = write((seller,id,body) => {
    fields(body,['name','categoryName','description','imageUrl','price','stockQuantity','isActive','sizes','expectedStock'])
    const before = id ? owned(one.get(seller,id)) : {isActive:1}
    if (body.expectedStock !== undefined) check(id && body.expectedStock===before.stockQuantity,
      'Tồn kho đã thay đổi. Hãy mở lại sản phẩm trước khi lưu.',409)
    const data = {...before,...body}
    const category = categories.find(c => c.categoryName===data.categoryName)
    check(category,'Danh mục không hợp lệ.')
    const sizes = Array.isArray(data.sizes) ? data.sizes : text(data.sizes,'Cỡ',100).split(',').map(s=>s.trim())
    check(sizes.length && sizes.every(s=>category.sizes.includes(s)) && new Set(sizes).size===sizes.length,
      'Chọn cỡ phù hợp với danh mục và không trùng nhau.')
    const values = [text(data.name,'Tên sản phẩm',150),category.categoryName,text(data.description,'Mô tả',2000,true),
      image(data.imageUrl),integer(data.price,1,'Giá'),integer(data.stockQuantity,0,'Tồn kho',2147483647),
      active(data.isActive),category.sizes.filter(s=>sizes.includes(s)).join(','),seller]
    if (id) {
      db.prepare(`UPDATE Products SET name=?,categoryName=?,description=?,imageUrl=?,price=?,stockQuantity=?,isActive=?,sizes=?
        WHERE sellerId=? AND id=?`).run(...values,id)
    } else {
      id = db.prepare(`INSERT INTO Products(name,categoryName,description,imageUrl,price,stockQuantity,isActive,sizes,sellerId,createdAt)
        VALUES(?,?,?,?,?,?,?,?,?,?)`).run(...values,new Date().toISOString()).lastInsertRowid
    }
    return one.get(seller,id)
  })
  router.post('/products',saveProduct)
  router.patch('/products/:id',saveProduct)
  router.delete('/products/:id',write((seller,id) => {
    const p = owned(one.get(seller,id))
    check(!p.ordered,'Sản phẩm đã có đơn. Bạn chỉ có thể ẩn sản phẩm.',409)
    check(!db.prepare('SELECT 1 FROM CartItems WHERE productId=?').get(id),'Sản phẩm đang nằm trong giỏ hàng. Hãy chọn ẩn.',409)
    db.prepare('DELETE FROM UserInteractions WHERE productId=?').run(id)
    db.prepare('DELETE FROM Products WHERE sellerId=? AND id=?').run(seller,id)
    return {message:'Đã xóa sản phẩm.'}
  }))

  const voucher = db.prepare(`SELECT v.*,EXISTS(SELECT 1 FROM Orders WHERE voucherId=v.id) AS used
    FROM Vouchers v WHERE sellerId=? AND id=?`)
  router.get('/vouchers',(req,res) => res.json(db.prepare(`SELECT v.*,EXISTS(SELECT 1 FROM Orders WHERE voucherId=v.id) AS used
    FROM Vouchers v WHERE sellerId=? ORDER BY id DESC`).all(req.userId)))
  const saveVoucher = write((seller,id,body) => {
    fields(body,['code','discountAmount','minOrderAmount','expiresAt','isActive'])
    const before = id ? owned(voucher.get(seller,id)) : {isActive:1,minOrderAmount:0}
    const data = {...before,...body}
    const code = text(data.code,'Mã giảm giá',64).toUpperCase()
    check(/^[A-Z0-9_-]+$/.test(code),'Mã chỉ gồm chữ không dấu, số, gạch ngang hoặc gạch dưới.')
    const amount = integer(data.discountAmount,1,'Mức giảm')
    const minimum = integer(data.minOrderAmount,0,'Giá trị tối thiểu')
    const iso = text(data.expiresAt,'Hạn sử dụng',30)
    const expiry = new Date(iso)
    check(Number.isFinite(+expiry) && expiry.toISOString()===iso.replace(/(\d{2})Z$/,(match,sec) =>
      iso.includes('.') ? match : sec+'.000Z'),'Hạn sử dụng phải là thời gian UTC hợp lệ.')
    const enabled = active(data.isActive)
    check(!enabled || +expiry>Date.now(),'Mã đang bật phải có hạn sử dụng trong tương lai.')
    check(!before.used || (before.discountAmount===amount && before.code===code),
      'Mã đã phát sinh đơn, không thể đổi mã hoặc mức giảm.',409)
    check(!db.prepare('SELECT id FROM Vouchers WHERE code=? COLLATE NOCASE AND id<>?').get(code,id || 0),
      'Mã giảm giá đã tồn tại.',409)
    const values = [code,amount,minimum,expiry.toISOString(),enabled,seller]
    if (id) db.prepare('UPDATE Vouchers SET code=?,discountAmount=?,minOrderAmount=?,expiresAt=?,isActive=? WHERE sellerId=? AND id=?')
      .run(...values,id)
    else id = db.prepare(`INSERT INTO Vouchers(code,discountAmount,minOrderAmount,expiresAt,isActive,sellerId,createdAt)
      VALUES(?,?,?,?,?,?,?)`).run(...values,new Date().toISOString()).lastInsertRowid
    return voucher.get(seller,id)
  })
  router.post('/vouchers',saveVoucher)
  router.patch('/vouchers/:id',saveVoucher)
  router.delete('/vouchers/:id',write((seller,id) => {
    const v = owned(voucher.get(seller,id))
    check(!v.used && !db.prepare('SELECT 1 FROM SavedVouchers WHERE voucherId=?').get(id),
      'Mã đã được lưu hoặc sử dụng. Hãy tắt mã thay vì xóa.',409)
    db.prepare('DELETE FROM Vouchers WHERE sellerId=? AND id=?').run(seller,id)
    return {message:'Đã xóa mã.'}
  }))
  router.post('/promotions',write((seller,id,body) => {
    fields(body,['title','content'])
    const title = text(body.title,'Tiêu đề',120)
    const content = text(body.content,'Nội dung',1000)
    const result = db.prepare(`INSERT INTO Notifications(userId,senderSellerId,type,title,content,createdAt)
      SELECT userId,followedSellerId,'PROMOTION',?,?,? FROM UserInteractions
      WHERE type='FOLLOW' AND followedSellerId=? AND userId<>?`).run(title,content,new Date().toISOString(),seller,seller)
    return {sent:result.changes}
  }))
  require('./sellerOrders')(router,db,write,owned)
  require('./dashboard')(router,db)
}
