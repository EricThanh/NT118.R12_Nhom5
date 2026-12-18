# Máy chủ NT118.R12

Đã kiểm tra với Node.js 24 trên Windows.

1. Bật máy chủ trước. Bấm đúp `start-backend.bat` ở gốc project. Hoặc mở terminal trong `backend` và chạy `npm start` (nếu vừa clone thì chạy `npm ci` một lần trước đó). Giữ cửa sổ này mở.
2. Mở http://127.0.0.1:3000/health trên laptop. Kết quả mong đợi là `{"status":"ok","schemaVersion":1}`.
3. Bật Android Emulator rồi bấm Run bản debug trong Android Studio. App gọi http://10.0.2.2:3000/ qua BuildConfig.BASE_URL. Splash kiểm tra phiên đã lưu. Nếu phiên còn hạn, ứng dụng mở thẳng trang chủ.
4. Để thử lỗi, dừng máy chủ bằng Ctrl+C và mở lại app. Khi thông báo lỗi xuất hiện, bật lại máy chủ và chọn “Thử lại”.

## Dữ liệu và kiểm thử

- Máy chủ tự tạo `data/shop.sqlite`, bật khóa ngoại, chạy migration 001 và nạp dữ liệu khi chưa có người dùng. Khóa JWT phát triển được tạo trong `data/.dev-key`. Không đưa thư mục này hay `.env` lên Git.
- Không cần cấu hình để chạy mặc định. Nếu cần, sao chép `.env.example` thành `.env`. DB_NAME chỉ nhận tên tệp .sqlite trong data. Ngoài môi trường phát triển phải cung cấp JWT_SECRET ngẫu nhiên dài ít nhất 32 ký tự.
- Ba tài khoản mẫu dùng mật khẩu `123456` gồm `buyer@test.com`, `seller1@test.com` và `seller2@test.com`. Chỉ dùng dữ liệu mẫu để phát triển.
- Trong backend, chạy `npm test` để kiểm thử trên database tạm riêng. Dừng máy chủ trước khi chạy `npm run reset-db` vì lệnh này xóa toàn bộ dữ liệu trong database đang cấu hình và tạo lại mẫu.
- Nếu PowerShell chặn npm.ps1, dùng `npm.cmd` thay cho `npm`.

## Giai đoạn 2

- Đăng ký bằng họ tên (ô “Tên đăng nhập”), email và mật khẩu từ 6 ký tự, tối đa 72 byte. Đăng ký thành công sẽ tự đăng nhập. Khi đăng nhập lại, dùng email.
- Trong Tài khoản, chọn Sửa thông tin để cập nhật hồ sơ. Ảnh đại diện và biểu trưng cửa hàng nhận đường dẫn HTTPS. Chọn Cửa hàng của tôi để mở shop hoặc vào shop hiện có.
- Trong Địa chỉ, chọn một thẻ rồi bấm Dùng địa chỉ này để đặt mặc định. Bấm bút chì để sửa hoặc xóa. Địa chỉ đã có đơn được giữ lại, khi thay đổi thông tin sẽ tạo địa chỉ mặc định mới.
- Đăng xuất cần có mạng để máy chủ thu hồi phiên. Tệp data/shop.sqlite.sessions chứa mã phiên và hạn dùng. Xóa tệp khi máy chủ đã dừng sẽ đăng xuất mọi tài khoản. Chỉ chạy một máy chủ cho mỗi database.
- API công khai gồm GET /health, POST /auth/register và POST /auth/login. Các API còn lại yêu cầu Authorization dạng Bearer với JWT của tài khoản.
- POST /auth/logout, GET và PATCH /me, POST /me/shop, GET và POST /addresses, PATCH và DELETE /addresses/:id, PATCH /addresses/:id/default.
- npm test tự tạo dữ liệu riêng. AccountApiTest trên JVM chỉ chạy khi NT118_TEST_PORT trỏ đến cổng của bản server thử nghiệm mới, sử dụng database tạm riêng. Không trỏ biến này đến server chính.
## Giai đoạn 3

- Trang chủ hiển thị sản phẩm mới và tối đa ba sản phẩm trên banner. Chạm dấu chấm để đổi sản phẩm. Bốn ô lần lượt lọc theo nam, nữ, trẻ em và cửa hàng có mã còn hạn đang bật.
- Nhập từ khóa rồi bấm tìm trên bàn phím hoặc Tất cả. Trong danh sách, thử “giay”, “ao so mi”, chọn nhóm hàng, cỡ và khoảng giá. Các cỡ được chọn kết hợp theo điều kiện khớp ít nhất một cỡ. Cuộn để xem thêm. Đặt lại xóa các bộ lọc, giữ từ khóa.
- Vào Tất cả → Sắp xếp → Đã xem gần đây để xem lịch sử. Chọn Mới nhất để trở về danh sách thông thường. Phổ biến tính tổng số dòng VIEW và FAVORITE theo sản phẩm, mỗi tài khoản tối đa một dòng mỗi loại. Bán chạy dùng tổng số lượng trong đơn hoàn thành.
- Trong chi tiết, chạm Xem thêm dưới mô tả để xem cửa hàng, theo dõi hoặc bỏ theo dõi và mở sản phẩm tương tự. Xem tất cả trong phần đánh giá hiển thị nội dung, cỡ, sao và thời điểm. Chỉ tính đơn đã hoàn thành.
- Chạm trái tim để lưu hoặc bỏ yêu thích. Trong danh sách yêu thích, giữ sản phẩm hoặc bấm dấu trừ khi số lượng còn một để bỏ. Nút Xóa tất cả có bước xác nhận. Số lượng trên thẻ chỉ là lựa chọn tạm. Chức năng giỏ hàng thuộc GĐ4.
- API yêu cầu JWT. GET /categories trả 10 danh mục và cỡ. GET /products hỗ trợ q, categoryName, group, audience, sale=1, sellerId, minPrice, maxPrice, size (phân cách bằng dấu phẩy), sort (newest, popular, best, priceAsc, priceDesc), scope (history, favorites), page và limit (1–50). GET /products/:id ghi nhận lần xem và trả dữ liệu chi tiết.
- PUT hoặc DELETE /favorites/:id để lưu hoặc bỏ yêu thích. DELETE /favorites xóa toàn bộ yêu thích của tài khoản đang đăng nhập. PUT hoặc DELETE /shops/:id/follow để theo dõi hoặc bỏ theo dõi.
## Giai đoạn 4

1. Đăng nhập buyer@test.com, chọn cỡ và số lượng tại chi tiết hoặc bấm dấu cộng trên thẻ. Khi thêm từ Yêu thích, chọn lần lượt cỡ cho từng sản phẩm trong kết quả hiện tại. Giỏ chưa giữ tồn.
2. Trong giỏ, dấu ✓ đánh dấu dòng được đặt. Chạm dòng để chọn hoặc bỏ chọn. Tìm kiếm chỉ lọc phần hiển thị. Giữ dòng hoặc giảm từ một về không để xác nhận xóa.
3. Nhập mã rồi bấm Áp dụng. Mỗi cửa hàng dùng tối đa một mã, phân cách các mã bằng dấu phẩy. Giữ ô mã để xem mã đã lưu. Ví dụ với một đôi Nike React Miler và một áo sơ mi trắng, GIAY100, AO50 giảm tổng cộng 150.000đ. HETHAN dùng để thử lỗi.
4. Chọn Thanh toán, chạm thông tin giao hàng để chọn địa chỉ mặc định hoặc thêm địa chỉ. Chạm phương thức để chọn trả khi nhận hàng hoặc mô phỏng. Kiểm tra tổng từng shop rồi bấm Đặt hàng. Không tính phí giao. Nếu mất kết nối khi gửi, kiểm tra Đơn hàng của tôi trước khi thử lại.
5. Thanh toán mô phỏng xử lý từng đơn riêng, không chuyển tiền thật. Khi thất bại hoặc bỏ qua, mở Đơn hàng của tôi để thanh toán lại. Chạm thẻ đơn để xem chi tiết. Đơn đã xác nhận nằm trong Tất cả. Mua lại dùng giá và tồn kho hiện tại.
6. API dùng JWT. GET và POST /cart, POST /cart/batch, PATCH và DELETE /cart/:id, GET /me/vouchers, POST /checkout/preview, GET và POST /orders, GET /orders/:id, POST /orders/:id/pay. Gửi cartItemIds và voucherCodes cho bước xem trước. Khi đặt gửi thêm addressId, paymentMethod và quoteHash từ kết quả xem trước. Thanh toán mô phỏng nhận success dạng boolean.
7. Chạy npm test trong backend để kiểm tra trên dữ liệu tạm. Không dùng reset-db trên database chính khi thử mua hàng.
## Giai đoạn 5

1. Mở Tài khoản → Cửa hàng của tôi. Dùng seller1@test.com để xem shop giày hoặc seller2@test.com để xem shop quần áo. Mật khẩu mẫu là 123456.
2. Trong Sản phẩm, chọn dấu cộng để thêm, bấm bút chì để sửa. Nút ảnh mở ô nhập một đường dẫn HTTPS và mô tả. Chọn danh mục và các cỡ dùng chung tồn kho. Lưu nháp đưa sản phẩm vào Đã ẩn. Trong menu thùng rác có ẩn, đăng bán lại hoặc xóa nếu chưa có đơn và không nằm trong giỏ.
3. Mở Quản lý mã giảm giá dưới doanh thu hôm nay hoặc trong menu lọc sản phẩm. Có thể tạo mã, sửa, bật/tắt và xóa mã chưa dùng, chưa lưu. Giá trị tính bằng đồng. Hạn dùng nhập theo dd/MM/yyyy HH:mm trên máy ảo, lưu UTC. Mã đã phát sinh đơn giữ nguyên mã và mức giảm.
4. Trong Đơn hàng, chạm một đơn để xem chi tiết. COD đi qua Mới → Chờ giao → Đang giao → Hoàn thành. Người mua phải thanh toán thành công để xác nhận đơn mô phỏng. Hủy chỉ được phép trước khi giao và chưa thu tiền. Hàng được hoàn đúng một lần. Thông báo trạng thái được ghi cho người mua.
5. Tổng quan hiển thị tuần từ thứ Hai đến Chủ nhật theo giờ Việt Nam. Bấm Tuần này để đổi kỳ. Chạm cột hoặc tên ngày để xem doanh thu ngày. Doanh thu là tổng tiền sau giảm của đơn hoàn thành trong kỳ. Số đơn trong tuần tính theo ngày đặt. Đơn mới, cần giao và hết hàng là số liệu hiện tại. Xếp hạng tuần theo lượng bán, số tiền từng sản phẩm là giá trị trước giảm. Trang chủ hiển thị hai sản phẩm bán chạy nhất từ trước tới nay.
6. Các API dưới /seller cần JWT của tài khoản có cửa hàng. GET /dashboard?week=0 (tuần trước dùng -1), GET/POST /products, GET/PATCH/DELETE /products/:id, GET/POST /vouchers, PATCH/DELETE /vouchers/:id, GET /orders, GET /orders/:id, PATCH /orders/:id/status. Máy chủ xác định shop từ phiên đăng nhập.
7. Chạy npm test trong backend để kiểm tra quyền, sản phẩm, voucher, trạng thái, hoàn kho và doanh thu trên database tạm. Không cần đặt lại dữ liệu chính.
## Giai đoạn 6

Chạy `.\test-all.bat` từ gốc dự án. Xem [danh sách kiểm tra](../CHECKLIST.md) để thử trên máy ảo.

- PUT /order-items/:id/review nhận reviewRating từ 1 đến 5 và reviewText tối đa 1.000 ký tự cho dòng hàng đã hoàn thành của người mua.
- GET /notifications?page=1&limit=15 và GET /notifications/unread-count chỉ trả dữ liệu của tài khoản đang đăng nhập. PATCH /notifications/:id/read và PATCH /notifications/read-all trả số chưa đọc mới.
- POST /seller/promotions nhận title và content. Máy chủ tự chọn người đang theo dõi shop và trả số người nhận trong sent. Thông báo hiển thị trong ứng dụng khi mở lại hộp thư.