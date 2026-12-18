const { check, text } = require('./validation')

const groups = ['Giày','Áo','Quần','Phụ kiện']
const audiences = ['nam','nữ','trẻ em']
const clothing = ['S','M','L','XL','XXL']
const sizes = [Array.from({length:9}, (_,i) => String(36+i)), clothing, clothing, ['FREE']]
const categories = groups.flatMap((group,i) => (i === 3 ? [''] : audiences).map(audience => ({
  categoryName: [group,audience].filter(Boolean).join(' '), group, audience, sizes: sizes[i]
})))

function number(value, min = 1, max = Number.MAX_SAFE_INTEGER) {
  check(typeof value === 'string' && /^\d+$/.test(value) && +value >= min && +value <= max, 'Giá trị số không hợp lệ.')
  return +value
}

function options(query, user) {
  const { q='', categoryName='', group='', audience='', size='', sort='newest', scope='', sale='0' } = query
  const keys = ['q','categoryName','group','audience','size','sort','scope','sale','minPrice','maxPrice','page','limit','sellerId']
  check(Object.keys(query).every(key => keys.includes(key) && typeof query[key] === 'string'), 'Tham số tìm kiếm không hợp lệ.')
  check(!categoryName || categories.some(c => c.categoryName === categoryName), 'Danh mục không hợp lệ.')
  check(!group || groups.includes(group), 'Nhóm hàng không hợp lệ.')
  check(!audience || audiences.includes(audience), 'Đối tượng không hợp lệ.')
  check(['0','1'].includes(sale) && ['','favorites','history'].includes(scope), 'Bộ lọc không hợp lệ.')
  check(['newest','popular','best','priceAsc','priceDesc'].includes(sort), 'Cách sắp xếp không hợp lệ.')
  const selected = size ? size.split(',') : []
  check(selected.length <= 15 && selected.every(s => sizes.flat().includes(s)), 'Cỡ không hợp lệ.')
  const low = number(query.minPrice ?? '0', 0)
  const high = number(query.maxPrice ?? '999999999999999', 0)
  check(low <= high, 'Khoảng giá không hợp lệ.')
  const page = number(query.page ?? '1', 1, 1000000)
  const limit = number(query.limit ?? '12', 1, 50)
  return {page, params:{user, low, high, limit, offset:(page-1)*limit, categoryName, group, audience, sort, scope,
    sale:+sale, seller: query.sellerId === undefined ? null : number(query.sellerId),
    sizes: JSON.stringify(selected), q: q.trim() ? text(q,'Từ khóa',120).replace(/\s+/g,' ') : '',
    now:new Date().toISOString()}}
}

module.exports = function catalog(app, db, authorize) {
  db.exec(`CREATE TEMP VIEW IF NOT EXISTS CatalogProducts AS
    WITH totals AS (
      SELECT i.productId, SUM(i.quantity) sold, COUNT(i.reviewRating) reviewCount,
             ROUND(AVG(i.reviewRating),1) rating
      FROM OrderItems i JOIN Orders o ON o.id=i.orderId WHERE o.status='COMPLETED' GROUP BY i.productId
    )
    SELECT p.*, u.shopName, COALESCE(t.sold,0) sold, COALESCE(t.reviewCount,0) reviewCount, t.rating,
      (SELECT COUNT(*) FROM UserInteractions x WHERE x.productId=p.id AND x.type IN ('VIEW','FAVORITE')) popularity
    FROM Products p JOIN Users u ON u.id=p.sellerId LEFT JOIN totals t ON t.productId=p.id WHERE p.isActive=1`)

  const list = db.prepare(`WITH matches AS (
    SELECT p.*, f.lastActionAt favoriteAt, h.lastActionAt viewedAt
    FROM CatalogProducts p
    LEFT JOIN UserInteractions f ON f.userId=@user AND f.productId=p.id AND f.type='FAVORITE'
    LEFT JOIN UserInteractions h ON h.userId=@user AND h.productId=p.id AND h.type='VIEW'
    WHERE (@scope='' OR (@scope='favorites' AND f.id IS NOT NULL) OR (@scope='history' AND h.id IS NOT NULL))
      AND (@seller IS NULL OR p.sellerId=@seller)
      AND (@categoryName='' OR p.categoryName=@categoryName)
      AND (@group='' OR instr(p.categoryName,@group)=1)
      AND (@audience='' OR substr(p.categoryName,-length(@audience))=@audience)
      AND (@q='' OR instr(unaccent(p.name),unaccent(@q))>0)
      AND p.price BETWEEN @low AND @high
      AND (@sizes='[]' OR EXISTS(SELECT 1 FROM json_each(@sizes) s WHERE instr(','||p.sizes||',', ','||s.value||',')>0))
      AND (@sale=0 OR EXISTS(SELECT 1 FROM Vouchers v WHERE v.sellerId=p.sellerId AND v.isActive=1 AND v.expiresAt>@now))
  ), selected AS (
    SELECT * FROM matches ORDER BY
      CASE WHEN @sort='priceAsc' THEN price END ASC,
      CASE WHEN @sort='priceDesc' THEN price END DESC,
      CASE WHEN @sort='popular' THEN popularity END DESC,
      CASE WHEN @sort='best' THEN sold END DESC,
      CASE WHEN @scope='history' THEN viewedAt WHEN @scope='favorites' THEN favoriteAt END DESC,
      createdAt DESC, id DESC LIMIT @limit OFFSET @offset
  ) SELECT * FROM (SELECT COUNT(*) total FROM matches) LEFT JOIN selected ON 1`)

  app.use(['/categories','/products','/favorites','/shops'], authorize)
  app.get('/categories', (req,res) => res.json(categories))
  app.get('/products', (req,res) => {
    const {page,params} = options(req.query,req.userId)
    const rows = list.all(params)
    const items = rows.filter(r => r.id != null).map(({total,favoriteAt,...p}) => ({...p,isFavorite:!!favoriteAt}))
    res.json({items,total:rows[0].total,page,limit:params.limit})
  })

  const product = db.prepare('SELECT * FROM CatalogProducts WHERE id=?')
  const favorite = db.prepare("SELECT 1 FROM UserInteractions WHERE type='FAVORITE' AND userId=? AND productId=?")
  const viewed = db.prepare(`INSERT INTO UserInteractions(userId,type,productId,lastActionAt) VALUES(?,'VIEW',?,?)
    ON CONFLICT(userId,type,productId) WHERE productId IS NOT NULL DO UPDATE SET lastActionAt=excluded.lastActionAt`)
  const shop = db.prepare(`SELECT id,shopName,shopDescription,shopLogoUrl,
    EXISTS(SELECT 1 FROM UserInteractions WHERE userId=? AND type='FOLLOW' AND followedSellerId=u.id) following
    FROM Users u WHERE id=? AND shopName IS NOT NULL`)
  const reviews = db.prepare(`SELECT i.reviewRating,i.reviewText,i.reviewedAt,i.size,u.fullName
    FROM OrderItems i JOIN Orders o ON o.id=i.orderId JOIN Users u ON u.id=o.buyerId
    WHERE o.status='COMPLETED' AND i.productId=? AND i.reviewRating IS NOT NULL ORDER BY i.reviewedAt DESC,i.id DESC`)
  const similar = db.prepare(`SELECT p.*, EXISTS(SELECT 1 FROM UserInteractions f WHERE f.productId=p.id AND f.type='FAVORITE' AND f.userId=@user) liked
    FROM CatalogProducts p WHERE p.id<>@id AND instr(p.categoryName,@group)=1
    ORDER BY (p.categoryName=@category) DESC,p.sold DESC,p.id DESC LIMIT 6`)

  app.get('/products/:id', (req,res) => {
    const id = number(req.params.id)
    const p = product.get(id)
    check(p,'Sản phẩm không còn được bán.',404)
    const user = req.userId
    viewed.run(user,id,new Date().toISOString())
    const seller = shop.get(user,p.sellerId)
    const related = similar.all({id,user,category:p.categoryName,group:groups.find(g => p.categoryName.startsWith(g))})
    res.json({...p,isFavorite:!!favorite.get(user,id), shop:{...seller,following:!!seller.following,own:user===seller.id},
      reviews:reviews.all(id), similar:related.map(({liked,...item}) => ({...item,isFavorite:!!liked}))})
  })

  app.put('/favorites/:id', (req,res) => {
    const id = number(req.params.id)
    check(product.get(id),'Sản phẩm không còn được bán.',404)
    db.prepare("INSERT INTO UserInteractions(userId,type,productId,lastActionAt) VALUES(?,'FAVORITE',?,?) ON CONFLICT DO NOTHING")
      .run(req.userId,id,new Date().toISOString())
    res.json({isFavorite:true})
  })
  app.delete('/favorites/:id', (req,res) => {
    db.prepare("DELETE FROM UserInteractions WHERE userId=? AND type='FAVORITE' AND productId=?").run(req.userId,number(req.params.id))
    res.json({isFavorite:false})
  })
  app.delete('/favorites', (req,res) => {
    db.prepare("DELETE FROM UserInteractions WHERE userId=? AND type='FAVORITE'").run(req.userId)
    res.json({message:'Đã xóa danh sách yêu thích.'})
  })
  app.put('/shops/:id/follow', (req,res) => {
    const id = number(req.params.id)
    check(id !== req.userId,'Không thể tự theo dõi cửa hàng của mình.')
    check(shop.get(req.userId,id),'Không tìm thấy cửa hàng.',404)
    db.prepare("INSERT INTO UserInteractions(userId,type,followedSellerId,lastActionAt) VALUES(?,'FOLLOW',?,?) ON CONFLICT DO NOTHING")
      .run(req.userId,id,new Date().toISOString())
    res.json({following:true})
  })
  app.delete('/shops/:id/follow', (req,res) => {
    db.prepare("DELETE FROM UserInteractions WHERE userId=? AND type='FOLLOW' AND followedSellerId=?").run(req.userId,number(req.params.id))
    res.json({following:false})
  })
}

module.exports.categories = categories
