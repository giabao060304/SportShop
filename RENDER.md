# Đưa SportShop lên Render

Một Web Service chạy cả React và Spring Boot. Docker build Vite rồi đóng gói thư mục `dist` vào JAR. Trình duyệt gọi `/api` trên cùng tên miền. Cấu hình này sử dụng PostgreSQL bên ngoài (ví dụ Neon) và Cloudinary.

## Triển khai lần đầu

1. Đẩy các thay đổi lên nhánh Git muốn triển khai. Kiểm tra `render.yaml`, `Dockerfile.render` và `.dockerignore` nằm ở thư mục gốc của kho Git. Giữ `application-local.*` và `.env.local` trên máy cá nhân.
2. Vào [Render Dashboard](https://dashboard.render.com/), chọn **New → Blueprint**, kết nối kho Git và chọn nhánh đã cập nhật. Giữ đường dẫn `render.yaml` tại gốc. Render sẽ dùng `Dockerfile.render` cho cả hai phần của dự án.
3. Điền 8 giá trị trong bảng bên dưới rồi xác nhận triển khai. Render tự tạo `JWT_SECRET`. Không cần cấu hình `VITE_API_URL`, Start Command hoặc cổng cố định.
4. Khi dịch vụ báo **Live**, mở địa chỉ HTTPS Render cấp. Thử tải lại `/products`, xem JSON tại `/api/products`, rồi đăng nhập tại `/login`. Render kiểm tra trạng thái qua `/index.html`.

## Các giá trị cần điền

Nếu dùng lại cấu hình trên máy, xem các khóa tương ứng trong `sportshop/src/main/resources/application-local.properties`. Chỉ nhập giá trị sau dấu `=` vào Render.

| Biến trên Render | Giá trị |
| --- | --- |
| `DB_URL` | `spring.datasource.url` dạng `jdbc:postgresql://HOST:5432/DATABASE?sslmode=require`. Giữ các tham số SSL của Neon. Tách tên và mật khẩu khỏi URL. |
| `DB_USERNAME` | `spring.datasource.username` |
| `DB_PASSWORD` | `spring.datasource.password` |
| `ADMIN_EMAIL` | Email quản trị do bạn kiểm soát |
| `ADMIN_PASSWORD` | Mật khẩu mạnh, riêng cho lần tạo tài khoản này |
| `CLOUDINARY_CLOUD_NAME` | `app.storage.cloudinary.cloud-name` |
| `CLOUDINARY_API_KEY` | `app.storage.cloudinary.api-key` |
| `CLOUDINARY_API_SECRET` | `app.storage.cloudinary.api-secret` |

**Dữ liệu và tài khoản.** Khi khởi động, Flyway tự áp dụng các migration còn thiếu. Nên thử trên một nhánh Neon riêng hoặc sao lưu trước khi dùng dữ liệu thật. Cơ sở dữ liệu mới có cấu trúc bảng và chưa có sản phẩm. Nếu email đã tồn tại, ứng dụng giữ nguyên mật khẩu và quyền hiện có. Hãy đổi mật khẩu của mọi tài khoản quản trị còn dùng mật khẩu mặc định trước khi công khai dịch vụ. Ảnh cũ lưu ở thư mục `uploads` trên máy cần được chuyển lên Cloudinary và cập nhật đường dẫn trong dữ liệu.

## Tính năng tùy chọn

- **Google Login** — Thêm `VITE_GOOGLE_CLIENT_ID` trong **Environment**, thêm địa chỉ HTTPS của dịch vụ vào **Authorized JavaScript origins** trong Google Cloud rồi build lại. Cả React và Spring Boot dùng cùng Client ID công khai. Không nhập Client Secret vào biến Vite.
- **Email OTP** — [Gói Free của Render](https://render.com/docs/free) chặn cổng SMTP 587 của Gmail. Để dùng tính năng này với cấu hình hiện có, chọn gói cho phép SMTP và đặt `MAIL_USERNAME`, `MAIL_PASSWORD` (mật khẩu ứng dụng Gmail).
- **Thanh toán** — Kiểm tra tài khoản nhận tiền VietQR trước khi nhận đơn. Có thể đặt `APP_PAYMENT_BANK_BIN`, `APP_PAYMENT_BANK_ACCOUNT` và `APP_PAYMENT_BANK_NAME` trong Environment. Cấu hình VNPay hiện dùng sandbox.

Nếu tạo Web Service thủ công, giữ **Root Directory** trống, chọn Docker, đặt **Dockerfile Path** thành `./Dockerfile.render`, **Docker Build Context** thành `.` và **Health Check Path** thành `/index.html`. Nhập thêm `JWT_SECRET` ngẫu nhiên, riêng tư, dài ít nhất 32 byte. Dockerfile đã đặt profile `render`.

Tham khảo [Render Blueprints](https://render.com/docs/infrastructure-as-code), [biến môi trường của Render](https://render.com/docs/environment-variables) và [Docker trên Render](https://render.com/docs/docker).
