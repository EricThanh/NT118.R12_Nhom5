CREATE TABLE Users (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 fullName TEXT NOT NULL,
 email TEXT NOT NULL COLLATE NOCASE UNIQUE,
 phone TEXT,
 passwordHash TEXT NOT NULL,
 avatarUrl TEXT,
 shopName TEXT CHECK(shopName IS NULL OR length(trim(shopName))>0),
 shopDescription TEXT,
 shopLogoUrl TEXT,
 createdAt TEXT NOT NULL
) STRICT;

CREATE TABLE Addresses (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 userId INTEGER NOT NULL REFERENCES Users,
 recipientName TEXT NOT NULL,
 recipientPhone TEXT NOT NULL,
 addressText TEXT NOT NULL,
 isDefault INTEGER NOT NULL DEFAULT 0 CHECK(isDefault IN (0,1))
) STRICT;
CREATE INDEX addressUser ON Addresses(userId);
CREATE UNIQUE INDEX defaultAddress ON Addresses(userId) WHERE isDefault=1;

CREATE TABLE Products (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 sellerId INTEGER NOT NULL REFERENCES Users,
 categoryName TEXT NOT NULL CHECK(categoryName IN ('Giày nam','Giày nữ','Giày trẻ em','Áo nam','Áo nữ','Áo trẻ em','Quần nam','Quần nữ','Quần trẻ em','Phụ kiện')),
 name TEXT NOT NULL,
 description TEXT,
 imageUrl TEXT,
 price INTEGER NOT NULL CHECK(price>0),
 stockQuantity INTEGER NOT NULL CHECK(stockQuantity>=0),
 isActive INTEGER NOT NULL DEFAULT 1 CHECK(isActive IN (0,1)),
 createdAt TEXT NOT NULL,
 sizes TEXT NOT NULL CHECK(length(trim(sizes))>0 AND sizes NOT LIKE '%,,%' AND sizes NOT LIKE ',%' AND sizes NOT LIKE '%,')
) STRICT;
CREATE INDEX productSeller ON Products(sellerId);
CREATE INDEX productNameIndex ON Products(name);
CREATE INDEX productCategory ON Products(categoryName);

CREATE TABLE UserInteractions (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 userId INTEGER NOT NULL REFERENCES Users,
 type TEXT NOT NULL,
 productId INTEGER REFERENCES Products,
 followedSellerId INTEGER REFERENCES Users CHECK(followedSellerId<>userId),
 lastActionAt TEXT NOT NULL,
 CHECK((type IN ('VIEW','FAVORITE') AND productId IS NOT NULL AND followedSellerId IS NULL)
 OR (type='FOLLOW' AND productId IS NULL AND followedSellerId IS NOT NULL))
) STRICT;
CREATE UNIQUE INDEX oneProductAction ON UserInteractions(userId,type,productId) WHERE productId IS NOT NULL;
CREATE UNIQUE INDEX oneFollow ON UserInteractions(userId,type,followedSellerId) WHERE followedSellerId IS NOT NULL;
CREATE INDEX interactionUser ON UserInteractions(userId);
CREATE INDEX interactionProduct ON UserInteractions(productId);
CREATE INDEX interactionSeller ON UserInteractions(followedSellerId);

CREATE TABLE CartItems (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 userId INTEGER NOT NULL REFERENCES Users,
 productId INTEGER NOT NULL REFERENCES Products,
 quantity INTEGER NOT NULL CHECK(quantity>0),
 size TEXT NOT NULL CHECK(length(trim(size))>0 AND instr(size,',')=0),
 UNIQUE(userId,productId,size)
) STRICT;
CREATE INDEX cartProduct ON CartItems(productId);

CREATE TABLE Vouchers (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 sellerId INTEGER NOT NULL REFERENCES Users,
 code TEXT NOT NULL UNIQUE,
 discountAmount INTEGER NOT NULL CHECK(discountAmount>0),
 minOrderAmount INTEGER NOT NULL DEFAULT 0 CHECK(minOrderAmount>=0),
 expiresAt TEXT NOT NULL,
 isActive INTEGER NOT NULL DEFAULT 1 CHECK(isActive IN (0,1)),
 createdAt TEXT NOT NULL
) STRICT;
CREATE INDEX voucherSeller ON Vouchers(sellerId);

CREATE TABLE SavedVouchers (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 userId INTEGER NOT NULL REFERENCES Users,
 voucherId INTEGER NOT NULL REFERENCES Vouchers,
 savedAt TEXT NOT NULL,
 UNIQUE(userId,voucherId)
) STRICT;
CREATE INDEX savedVoucher ON SavedVouchers(voucherId);

CREATE TABLE Orders (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 buyerId INTEGER NOT NULL REFERENCES Users,
 sellerId INTEGER NOT NULL REFERENCES Users,
 addressId INTEGER NOT NULL REFERENCES Addresses ON DELETE RESTRICT,
 voucherId INTEGER REFERENCES Vouchers,
 totalAmount INTEGER NOT NULL CHECK(totalAmount>0),
 paymentMethod TEXT NOT NULL CHECK(paymentMethod IN ('COD','ONLINE_DEMO')),
 status TEXT NOT NULL DEFAULT 'PENDING' CHECK(status IN ('PENDING','CONFIRMED','SHIPPING','COMPLETED','CANCELLED')),
 createdAt TEXT NOT NULL,
 completedAt TEXT,
 CHECK((status='COMPLETED')=(completedAt IS NOT NULL))
) STRICT;
CREATE INDEX buyerOrders ON Orders(buyerId,createdAt);
CREATE INDEX sellerOrders ON Orders(sellerId,status,completedAt);
CREATE INDEX orderAddress ON Orders(addressId);
CREATE INDEX orderVoucher ON Orders(voucherId);

CREATE TABLE OrderItems (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 orderId INTEGER NOT NULL REFERENCES Orders,
 productId INTEGER NOT NULL REFERENCES Products,
 productName TEXT NOT NULL,
 quantity INTEGER NOT NULL CHECK(quantity>0),
 unitPrice INTEGER NOT NULL CHECK(unitPrice>0),
 reviewRating INTEGER CHECK(reviewRating BETWEEN 1 AND 5),
 reviewText TEXT,
 reviewedAt TEXT,
 size TEXT NOT NULL,
 CHECK((reviewRating IS NULL)=(reviewedAt IS NULL)),
 UNIQUE(orderId,productId,size)
) STRICT;
CREATE INDEX itemProduct ON OrderItems(productId);

CREATE TABLE Notifications (
 id INTEGER PRIMARY KEY AUTOINCREMENT,
 userId INTEGER NOT NULL REFERENCES Users,
 senderSellerId INTEGER REFERENCES Users,
 type TEXT NOT NULL CHECK(type IN ('PROMOTION','MESSAGE','ORDER_STATUS')),
 title TEXT NOT NULL,
 content TEXT NOT NULL,
 orderId INTEGER REFERENCES Orders CHECK(type<>'ORDER_STATUS' OR orderId IS NOT NULL),
 createdAt TEXT NOT NULL,
 readAt TEXT
) STRICT;
CREATE INDEX inbox ON Notifications(userId,readAt);
CREATE INDEX notificationSender ON Notifications(senderSellerId);
CREATE INDEX notificationOrder ON Notifications(orderId);

CREATE TRIGGER requireShop BEFORE INSERT ON Products
WHEN (SELECT shopName FROM Users WHERE id=NEW.sellerId) IS NULL
BEGIN SELECT RAISE(ABORT,'Tài khoản chưa mở shop'); END;

CREATE TRIGGER keepShop BEFORE UPDATE OF shopName ON Users
WHEN NEW.shopName IS NULL AND EXISTS(SELECT 1 FROM Products WHERE sellerId=OLD.id)
BEGIN SELECT RAISE(ABORT,'Shop còn sản phẩm'); END;

CREATE TRIGGER keepSeller BEFORE UPDATE OF sellerId ON Products
WHEN NEW.sellerId<>OLD.sellerId AND (EXISTS(SELECT 1 FROM OrderItems WHERE productId=OLD.id)
 OR (SELECT shopName FROM Users WHERE id=NEW.sellerId) IS NULL)
BEGIN SELECT RAISE(ABORT,'Không thể chuyển sản phẩm'); END;

CREATE TRIGGER keepAddress BEFORE UPDATE OF userId,recipientName,recipientPhone,addressText ON Addresses
WHEN EXISTS(SELECT 1 FROM Orders WHERE addressId=OLD.id)
BEGIN SELECT RAISE(ABORT,'Hãy tạo địa chỉ mới'); END;

CREATE TRIGGER keepDiscount BEFORE UPDATE OF discountAmount ON Vouchers
WHEN NEW.discountAmount<>OLD.discountAmount AND EXISTS(SELECT 1 FROM Orders WHERE voucherId=OLD.id)
BEGIN SELECT RAISE(ABORT,'Mã đã được sử dụng'); END;

CREATE TRIGGER cartSizeInsert BEFORE INSERT ON CartItems
WHEN NOT EXISTS(SELECT 1 FROM Products WHERE id=NEW.productId AND instr(','||sizes||',', ','||NEW.size||',')>0)
BEGIN SELECT RAISE(ABORT,'Cỡ không hợp lệ'); END;

CREATE TRIGGER cartSizeUpdate BEFORE UPDATE OF productId,size ON CartItems
WHEN NOT EXISTS(SELECT 1 FROM Products WHERE id=NEW.productId AND instr(','||sizes||',', ','||NEW.size||',')>0)
BEGIN SELECT RAISE(ABORT,'Cỡ không hợp lệ'); END;
