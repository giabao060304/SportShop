# SportShop – Frontend (React + Vite)

## Chạy dự án
1. Chạy backend Spring Boot ở cổng 8080 (`./mvnw spring-boot:run`).
2. Trong thư mục này:
   ```
   npm install
   npm run dev
   ```
   Mở http://localhost:5173. Mọi request `/api` và `/uploads` tự chuyển sang `http://localhost:8080` (cấu hình trong `vite.config.js`), nên không bị lỗi CORS.

## Thanh toán VNPay
Trong `application.properties` của backend, đặt:
```
app.vnpay.return-url=http://localhost:5173/payment/result
```
VNPay sẽ chuyển khách về trang `/payment/result`, trang này gọi `GET /api/payments/vnpay-return` để xác thực kết quả. Khi dùng ngân hàng khác (ví dụ TPBank) chỉ cần đổi `app.vnpay.tmn-code` và `app.vnpay.hash-secret`.

## Đăng nhập Google (không bắt buộc)
Tạo file `.env.local`: `VITE_GOOGLE_CLIENT_ID=<client id>` (cùng client id backend đang dùng). Bỏ trống thì nút Google tự ẩn.

## Deploy
`npm run build` → thư mục `dist`. Đặt `VITE_API_URL` = địa chỉ backend, và thêm domain FE vào `app.cors.allowed-origins`.

## Cấu trúc
- `src/api.js` – gọi API, lưu JWT, xử lý lỗi `{message, errors}` của backend
- `src/state.jsx` – Auth, Cart, Toast, thông tin shop
- `src/pages` – trang khách; `src/pages/staff` – nhân viên; `src/pages/admin` – quản trị
