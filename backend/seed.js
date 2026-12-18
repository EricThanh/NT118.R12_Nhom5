const bcrypt = require('bcryptjs')

const catalog = [
  ['Giày nam', 'Giày Nike React Miler', 4250000],
  ['Giày nữ', 'Giày Nike Air Max 270', 2800000],
  ['Giày nam', 'Giày Nike Air Force 1', 3100000],
  ['Giày trẻ em', 'Giày chạy bộ Junior', 1500000],
  ['Giày nữ', 'Giày chạy bộ Pegasus', 3500000],
  ['Giày nam', 'Giày thể thao Ultraboost', 5000000],
  ['Giày nữ', 'Giày vải cổ thấp', 1650000],
  ['Giày trẻ em', 'Giày quai dán', 1750000],
  ['Giày nam', 'Giày da công sở', 2300000],
  ['Giày trẻ em', 'Giày bóng đá sân cỏ', 1800000],
  ['Giày nữ', 'Giày búp bê', 1550000],
  ['Áo nam', 'Áo sơ mi trắng', 320000],
  ['Áo nữ', 'Áo thun cổ tròn', 150000],
  ['Áo trẻ em', 'Áo khoác có mũ', 290000],
  ['Áo nam', 'Áo khoác da', 1200000],
  ['Áo nữ', 'Áo sơ mi lụa', 450000],
  ['Áo trẻ em', 'Áo thun sọc', 180000],
  ['Quần nam', 'Quần jean xanh', 550000],
  ['Quần nữ', 'Quần ống rộng', 390000],
  ['Quần trẻ em', 'Quần short kaki', 190000],
  ['Quần nữ', 'Quần giả váy', 270000],
  ['Quần nam', 'Quần tây', 590000],
  ['Quần trẻ em', 'Quần dài thể thao', 210000],
  ['Phụ kiện', 'Mũ lưỡi trai', 160000]
]

module.exports = function seed(db) {
  if (db.prepare('SELECT 1 FROM Users LIMIT 1').get()) return
  const now = Date.now()
  const day = offset => new Date(now + offset * 86400000).toISOString()
  const insert = (sql, ...params) => db.prepare(sql).run(...params).lastInsertRowid
  const account = (name, email, shop) => insert(
    'INSERT INTO Users(fullName,email,passwordHash,shopName,createdAt) VALUES(?,?,?,?,?)',
    name, email, bcrypt.hashSync('123456', 10), shop, day(-30))
  const buyer = account('Nguyễn Minh Anh', 'buyer@test.com', null)
  const shoes = account('Lê Minh', 'seller1@test.com', 'Giày Việt')
  const clothes = account('Trần Thu', 'seller2@test.com', 'Tủ đồ Thu')
  const address = insert('INSERT INTO Addresses(userId,recipientName,recipientPhone,addressText,isDefault) VALUES(?,?,?,?,?)',
    buyer, 'Nguyễn Minh Anh', '0901234567', '12 Nguyễn Huệ, TP.HCM', 1)

  const products = catalog.map(([category, name, price], i) => {
    const shoe = category.startsWith('Giày')
    const seller = shoe ? shoes : clothes
    const sizes = shoe ? '36,37,38,39,40,41,42,43,44' : category === 'Phụ kiện' ? 'FREE' : 'S,M,L,XL,XXL'
    const id = insert('INSERT INTO Products(sellerId,categoryName,name,price,stockQuantity,isActive,createdAt,sizes) VALUES(?,?,?,?,?,?,?,?)',
      seller, category, name, price, i === 9 ? 0 : 20, i === 10 ? 0 : 1, day(-20 + i / 24), sizes)
    return { id, seller, name, price, size: shoe ? '39' : 'M' }
  })
  const voucher = (seller, code, amount, days) => insert(
    'INSERT INTO Vouchers(sellerId,code,discountAmount,minOrderAmount,expiresAt,createdAt) VALUES(?,?,?,?,?,?)',
    seller, code, amount, 300000, day(days), day(-15))
  const discount = voucher(shoes, 'GIAY100', 100000, 30)
  voucher(clothes, 'AO50', 50000, 45)
  voucher(shoes, 'HETHAN', 20000, -1)
  insert('INSERT INTO SavedVouchers(userId,voucherId,savedAt) VALUES(?,?,?)', buyer, discount, day(-10))

  const orders = [
    [0, 'COMPLETED', 'Đã giao hàng'], [11, 'SHIPPING', 'Đang giao hàng'],
    [1, 'CONFIRMED', 'Đã xác nhận'], [12, 'CANCELLED', 'Đã hủy'],
    [2, 'PENDING', 'Chờ xác nhận']
  ]
  orders.forEach(([index, status, title], i) => {
    const p = products[index]
    const done = status === 'COMPLETED'
    const created = day(i - 5)
    const id = insert('INSERT INTO Orders(buyerId,sellerId,addressId,voucherId,totalAmount,paymentMethod,status,createdAt,completedAt) VALUES(?,?,?,?,?,?,?,?,?)',
      buyer, p.seller, address, done ? discount : null, p.price - (done ? 100000 : 0),
      i === 1 ? 'ONLINE_DEMO' : 'COD', status, created, done ? day(-2) : null)
    insert('INSERT INTO OrderItems(orderId,productId,productName,quantity,unitPrice,size,reviewRating,reviewText,reviewedAt) VALUES(?,?,?,?,?,?,?,?,?)',
      id, p.id, p.name, 1, p.price, p.size, done ? 5 : null, done ? 'Giày đi rất êm.' : null, done ? day(-1) : null)
    insert('INSERT INTO Notifications(userId,senderSellerId,type,title,content,orderId,createdAt) VALUES(?,?,?,?,?,?,?)',
      buyer, p.seller, 'ORDER_STATUS', title, p.name, id, done ? day(-2) : created)
  })
}
