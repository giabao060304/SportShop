# OOP, IoC và DI trong backend SportShop

## Theo dõi một lần đặt hàng

Khi khách gửi `POST /api/orders`, [OrderController](src/main/java/com/sportshop/order/controller/OrderController.java) lấy ID từ `@AuthenticationPrincipal` rồi gọi [OrderService.placeOrder](src/main/java/com/sportshop/order/service/OrderService.java).

1. `OrderService` khóa giỏ hàng, kiểm tra địa chỉ, lấy các biến thể và sắp xếp theo ID để các giao dịch trừ kho theo cùng thứ tự.
2. [OrderItem](src/main/java/com/sportshop/order/entity/OrderItem.java) kiểm tra sản phẩm, lưu lại tên và giá tại thời điểm mua. Cả đơn hàng và DTO dùng `lineTotal()` để tính thành tiền.
3. [OrderFactory](src/main/java/com/sportshop/order/service/OrderFactory.java) tạo đơn, tính phí giao hàng sau giảm giá và đặt hạn thanh toán cho VNPay. [ShippingPolicy](src/main/java/com/sportshop/common/setting/ShippingPolicy.java) đọc cùng cấu hình phí và ngưỡng miễn phí với API thông tin cửa hàng.
4. `OrderService` lưu đơn, trừ kho, ghi nhận mã giảm giá, xóa giỏ và ghi lịch sử trong cùng giao dịch `@Transactional`. Nếu một bước ném ngoại lệ nghiệp vụ, Spring hoàn tác các thay đổi trong giao dịch.

Các thao tác đọc nằm trong [OrderQueryService](src/main/java/com/sportshop/order/service/OrderQueryService.java). Khi xem đơn cá nhân hoặc lấy mã thanh toán, truy vấn phải khớp cả ID đơn và ID người dùng.

## Quy tắc nào đặt ở đâu?

| Khái niệm | Ví dụ trong dự án |
| --- | --- |
| OOP và tính đóng gói | [Order](src/main/java/com/sportshop/order/entity/Order.java) kiểm tra quy tắc trong `transitionTo()` và `markRefunded()`. Service không thể gọi setter trực tiếp cho trạng thái đơn và thanh toán. |
| IoC | Spring tạo và quản lý các bean như `Clock`, `GoogleIdTokenVerifier` và `Cloudinary`. [CloudinaryConfig](src/main/java/com/sportshop/common/config/CloudinaryConfig.java) chỉ tạo client khi cấu hình chọn Cloudinary. |
| DI qua constructor | `@RequiredArgsConstructor` của Lombok sinh constructor cho các trường `final` chưa khởi tạo. Spring truyền các đối tượng cần thiết vào constructor đó. |

Ví dụ, khi thêm trạng thái đơn, hãy kiểm tra [OrderStatus.canTransitionTo](src/main/java/com/sportshop/order/entity/OrderStatus.java), quy tắc của `Order`, thao tác kho và lịch sử trong [OrderStatusService](src/main/java/com/sportshop/order/service/OrderStatusService.java) và ràng buộc `ck_orders_status` trong PostgreSQL.

## Kiểm thử

Trong thư mục `sportshop`, chạy các test sau mà không cần PostgreSQL hay tài khoản Cloudinary thật.

```powershell
.\mvnw.cmd "-Dtest=OrderFactoryTest,CloudinaryConfigTest" test
```

[OrderFactoryTest](src/test/java/com/sportshop/order/service/OrderFactoryTest.java) truyền `Clock.fixed(...)` để kiểm tra chính xác thời điểm hết hạn. [CloudinaryConfigTest](src/test/java/com/sportshop/common/config/CloudinaryConfigTest.java) kiểm tra Spring khởi tạo bean với cấu hình cloud và local.

Bộ test tích hợp [SportshopAllTests](src/test/java/com/sportshop/SportshopAllTests.java) dùng Testcontainers khi không có `TEST_DB_URL`. Nếu cấu hình biến này, chỉ trỏ đến PostgreSQL dành riêng cho test vì bộ test xóa dữ liệu trước mỗi lần chạy.
