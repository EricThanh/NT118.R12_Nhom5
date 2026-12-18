# Kiểm tra cuối dự án NT118.R12

## Chạy trên Windows

Dùng Node.js 24 và JDK 21 của Android Studio. Từ thư mục gốc project, chạy `.\test-all.bat`. Lệnh này tự kiểm tra thư viện, chạy 19 bài backend, mở máy chủ riêng trên cổng ngẫu nhiên cho 6 bài Java/Retrofit và build APK debug. Mỗi lần chạy dùng dữ liệu mẫu trong thư mục tạm riêng và dọn sau khi kết thúc. Máy chủ cổng 3000 có thể chạy cùng lúc.

Kết quả đạt khi có `pass 19`, `fail 0`, `BUILD SUCCESSFUL`, `Android: 6/6` và mã thoát 0. APK ở `app/build/outputs/apk/debug/app-debug.apk`.

## Đã kiểm tra tự động

- [x] SQLite có 10 bảng nghiệp vụ, mở lại giữ dữ liệu. Đăng nhập, đăng ký, phân quyền, thu hồi phiên, địa chỉ mặc định.
- [x] Tìm “áo sơ mi” và “ao so mi” ra cùng sản phẩm. Kiểm tra bộ lọc, phân trang, yêu thích, lịch sử và theo dõi.
- [x] Đặt một phần giỏ, tách đơn hai shop, áp mã đúng shop, kiểm tra tồn chung các cỡ và hoàn tác toàn bộ khi lỗi.
- [x] Thanh toán mô phỏng, chống thu trùng, chuyển trạng thái, hủy đơn hợp lệ và trả tồn đúng một lần.
- [x] Quyền quản lý sản phẩm, mã giảm giá, đơn hàng và doanh thu từng shop.
- [x] Chỉ người mua được đánh giá đúng dòng hàng đã hoàn thành. Sửa sao không tăng số lượt.
- [x] Phân trang thông báo, đếm chưa đọc, đọc từng tin hoặc tất cả, chặn truy cập chéo. Khuyến mãi chỉ đến người đang theo dõi đúng shop.

## Cần xác nhận trực tiếp trên Android Emulator

Nếu máy chủ chưa chạy, mở `start-backend.bat`. Kiểm tra http://127.0.0.1:3000/health trả về trạng thái ok. Bật máy ảo trong Android Studio và chọn Run bản debug. Máy ảo dùng http://10.0.2.2:3000/. Các thao tác dưới đây thay đổi dữ liệu trên máy chủ đang chạy.

Tài khoản mẫu gồm buyer@test.com, seller1@test.com (giày), seller2@test.com (quần áo). Mật khẩu chung là 123456.

- [ ] Đăng nhập, mở lại ứng dụng, sửa hồ sơ và đổi địa chỉ mặc định. Đăng xuất rồi vào bằng tài khoản khác.
- [ ] Tìm kiếm có dấu và không dấu. Tìm chuỗi không khớp để xem trạng thái rỗng. Mở sản phẩm, kiểm tra cỡ, giá, yêu thích và theo dõi shop.
- [ ] Mua hàng của hai shop, áp voucher và kiểm tra hai đơn độc lập. Thử thanh toán mô phỏng thất bại rồi thử lại.
- [ ] Vào Cửa hàng của tôi, kiểm tra tồn kho, mã giảm, đơn và doanh thu. Hủy một đơn COD chưa giao. Hoàn thành đơn khác theo đúng thứ tự.
- [ ] Với người mua, chạm thẻ đơn đã giao, chọn Đánh giá hoặc Sửa đánh giá. Chọn sản phẩm và cỡ đã mua, chọn 1–5 sao rồi lưu. Mở lại chi tiết sản phẩm để đối chiếu sao, lượt đánh giá và số đã bán.
- [ ] Cho người mua theo dõi shop giày. Đăng nhập seller1, vào cửa hàng, bấm chuông và Gửi khuyến mãi. Kiểm tra số người nhận. Đăng nhập lại người mua, mở Tài khoản → Cài đặt · Thông báo. Mở tin, kiểm tra số chưa đọc và đánh dấu tất cả đã đọc. Với tin đơn hàng, kiểm tra nút Xem đơn.
- [ ] Kiểm tra danh sách trống, trạng thái đang tải và lỗi trên các màn mua bán. Dừng máy chủ, mở lại từng màn, chạm quay lại khi đang tải. Bật lại máy chủ và bấm Thử lại. Ứng dụng phải tiếp tục hoạt động, hiển thị thông báo tiếng Việt và không tạo đơn trùng.
