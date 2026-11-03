package com.sportshop.common.config;

import java.util.HashMap;
import java.util.Map;

/**
 * Mô tả tiếng Việt cho từng API. Khóa: "METHOD đường-dẫn" đúng như trong
 * controller.
 */
final class OpenApiDocs {

    record Doc(String summary, String description, String example) {
    }

    static final Map<String, Doc> DOCS = new HashMap<>();

    private OpenApiDocs() {
    }

    private static void add(String key, String summary, String description) {
        add(key, summary, description, null);
    }

    private static void add(String key, String summary, String description, String example) {
        DOCS.put(key, new Doc(summary, description, example));
    }

    static {
        // ======================= 01. XÁC THỰC =======================
        add("POST /api/auth/register", "Đăng ký tài khoản",
                "Tạo tài khoản khách hàng bằng email và mật khẩu (từ 8 ký tự). Trả về `token` để dùng ngay. "
                        + "Email đã tồn tại trả 409.",
                """
                        {
                          "email": "an@mail.com",
                          "password": "12345678",
                          "fullName": "Trần Văn An",
                          "phone": "0901234567"
                        }
                        """);

        add("POST /api/auth/login", "Đăng nhập bằng email và mật khẩu",
                "Trả về `token` (JWT). **Cách dùng:** copy giá trị `token` → bấm nút **Authorize** ở góc trên "
                        + "→ dán token vào ô Value (không gõ chữ Bearer) → Authorize. "
                        + "Tài khoản admin mặc định nằm trong ví dụ bên dưới.",
                """
                        {
                          "email": "admin@sportshop.local",
                          "password": "Admin@12345"
                        }
                        """);

        add("POST /api/auth/google", "Đăng nhập bằng Google",
                "Gửi `idToken` do Google cấp cho frontend. Chưa có tài khoản thì hệ thống tự đăng ký. "
                        + "Token sai hoặc hết hạn trả 401.",
                """
                        {
                          "idToken": "DAN_GOOGLE_ID_TOKEN_VAO_DAY"
                        }
                        """);

        add("POST /api/auth/forgot-password", "Quên mật khẩu: gửi mã OTP qua email",
                "Gửi OTP 6 số tới email (hiệu lực 5 phút, tối thiểu 60 giây mới xin lại được). "
                        + "**Luôn trả cùng một thông báo** dù email có tồn tại hay không, để không lộ email nào đã đăng ký.",
                """
                        {
                          "email": "an@mail.com"
                        }
                        """);

        add("POST /api/auth/reset-password", "Đặt lại mật khẩu bằng OTP",
                "Nhập OTP nhận qua email và mật khẩu mới. Mỗi mã chỉ dùng một lần, nhập sai quá 5 lần thì mã bị hủy "
                        + "và phải xin mã mới.",
                """
                        {
                          "email": "an@mail.com",
                          "otp": "123456",
                          "newPassword": "matkhaumoi123"
                        }
                        """);

        // ======================= 02. TÀI KHOẢN =======================
        add("GET /api/users/me", "Xem hồ sơ của tôi", "Trả thông tin người dùng đang đăng nhập (không có mật khẩu).");

        add("PUT /api/users/me", "Cập nhật hồ sơ", "Đổi họ tên và số điện thoại. Email không đổi được.", """
                {
                  "fullName": "Trần Văn An",
                  "phone": "0901234567"
                }
                """);

        add("PUT /api/users/me/password", "Đổi mật khẩu",
                "Cần nhập đúng mật khẩu cũ. Thành công trả 204 (không có nội dung).", """
                        {
                          "oldPassword": "12345678",
                          "newPassword": "matkhaumoi123"
                        }
                        """);

        // ======================= 03. SỔ ĐỊA CHỈ =======================
        add("GET /api/users/me/addresses", "Danh sách địa chỉ của tôi", "Địa chỉ mặc định đứng đầu danh sách.");

        add("POST /api/users/me/addresses", "Thêm địa chỉ giao hàng",
                "Địa chỉ đầu tiên luôn tự thành mặc định. Đặt `defaultAddress = true` để đổi mặc định.", """
                        {
                          "receiverName": "Trần Văn An",
                          "phone": "0901234567",
                          "province": "Hà Nội",
                          "district": "Cầu Giấy",
                          "ward": "Dịch Vọng",
                          "street": "12 Trần Thái Tông",
                          "defaultAddress": true
                        }
                        """);

        add("PUT /api/users/me/addresses/{id}", "Sửa địa chỉ", "Chỉ sửa được địa chỉ của chính mình.", """
                {
                  "receiverName": "Trần Văn An",
                  "phone": "0901234567",
                  "province": "Hà Nội",
                  "district": "Cầu Giấy",
                  "ward": "Dịch Vọng Hậu",
                  "street": "12 Trần Thái Tông",
                  "defaultAddress": false
                }
                """);

        add("PUT /api/users/me/addresses/{id}/default", "Đặt làm địa chỉ mặc định", "Trả 204 khi thành công.");

        add("DELETE /api/users/me/addresses/{id}", "Xóa địa chỉ",
                "Xóa địa chỉ mặc định thì địa chỉ mới nhất còn lại sẽ thành mặc định.");

        // ======================= 04. THÔNG TIN SHOP =======================
        add("GET /api/shop-info", "Thông tin shop",
                "Tên shop, **số điện thoại để khách liên hệ đổi trả**, phí ship cố định và ngưỡng miễn phí ship.");

        // ======================= 05. SẢN PHẨM (CÔNG KHAI) =======================
        add("GET /api/products", "Tìm kiếm, lọc và phân trang sản phẩm",
                "Chỉ trả sản phẩm đang bán. Điền tham số nào thì lọc theo tham số đó, các bộ lọc kết hợp được với nhau. "
                        + "Lọc theo danh mục cha sẽ gồm cả sản phẩm của danh mục con. "
                        + "`sort` nhận: `newest` (mặc định), `price_asc`, `price_desc`, `name`, `rating`. "
                        + "Lưu ý: ở API này `size` là **kích cỡ áo** (M, L...), còn số sản phẩm mỗi trang là `limit`.");

        add("GET /api/products/{slug}", "Chi tiết sản phẩm theo slug",
                "Gồm ảnh, các biến thể (size, màu) kèm tồn kho, điểm đánh giá. Ví dụ slug: `ao-thun-nike-dri-fit-pro`.");

        // ======================= 06. DANH MỤC & THƯƠNG HIỆU =======================
        add("GET /api/categories", "Cây danh mục", "Danh mục cha chứa danh mục con (`children`).");
        add("GET /api/brands", "Danh sách thương hiệu", "Sắp theo tên.");

        // ======================= 07. GIỎ HÀNG =======================
        add("GET /api/cart", "Xem giỏ hàng",
                "Giá lấy theo giá hiện tại của sản phẩm. `available = false` ở dòng nào nghĩa là dòng đó hết hàng hoặc "
                        + "ngừng bán. Giỏ hàng **không giữ chỗ tồn kho**, tồn kho chỉ bị trừ khi đặt hàng.");

        add("POST /api/cart/items", "Thêm sản phẩm vào giỏ",
                "`variantId` là id biến thể (size + màu), lấy từ chi tiết sản phẩm. Thêm trùng biến thể thì cộng dồn số lượng. "
                        + "Vượt tồn kho trả 409.",
                """
                        {
                          "variantId": 1,
                          "quantity": 2
                        }
                        """);

        add("PUT /api/cart/items/{itemId}", "Đổi số lượng một dòng trong giỏ",
                "`itemId` là id dòng trong giỏ (không phải variantId).", """
                        {
                          "quantity": 3
                        }
                        """);

        add("DELETE /api/cart/items/{itemId}", "Xóa một dòng khỏi giỏ", "Trả về giỏ hàng sau khi xóa.");
        add("DELETE /api/cart", "Xóa toàn bộ giỏ hàng", "Trả 204.");

        // ======================= 08. MÃ GIẢM GIÁ =======================
        add("POST /api/coupons/validate", "Kiểm tra mã giảm giá trước khi đặt",
                "Chưa dùng mã, chỉ tính thử số tiền được giảm. Mã không đạt điều kiện trả 400 kèm lý do "
                        + "(hết hạn, hết lượt, chưa đủ giá trị tối thiểu, bạn đã dùng hết số lần).",
                """
                        {
                          "code": "GIAM10",
                          "subtotal": 1250000
                        }
                        """);

        // ======================= 09. ĐẶT HÀNG =======================
        add("POST /api/orders", "Đặt hàng từ giỏ hàng",
                "Toàn bộ trong **một transaction**: kiểm tra giỏ, chụp giá và địa chỉ, áp mã, trừ tồn kho, xóa giỏ. "
                        + "Một sản phẩm hết hàng thì cả đơn bị hủy bỏ (trả 409). "
                        + "Phí ship 30.000đ, **miễn phí khi tiền hàng sau giảm giá từ 1.000.000đ**. "
                        + "`paymentMethod`: `COD` hoặc `VNPAY`. Đơn VNPAY có hạn thanh toán 30 phút, quá hạn tự hủy và hoàn lại kho. "
                        + "Bắt buộc phải đăng nhập.",
                """
                        {
                          "addressId": 1,
                          "paymentMethod": "COD",
                          "couponCode": "GIAM10",
                          "note": "Giao giờ hành chính"
                        }
                        """);

        add("GET /api/orders", "Lịch sử đơn hàng của tôi", "Có phân trang, lọc theo `status`, đơn mới nhất trước.");
        add("GET /api/orders/{id}", "Chi tiết đơn hàng của tôi", "Chỉ xem được đơn của chính mình.");

        add("PUT /api/orders/{id}/cancel", "Khách hủy đơn",
                "Chỉ hủy được khi đơn ở trạng thái `PENDING` hoặc `CONFIRMED`. Hủy xong tồn kho và lượt dùng mã được trả lại. "
                        + "Đã đóng gói hoặc đang giao thì liên hệ shop.");

        // ======================= 10. THANH TOÁN VNPAY =======================
        add("POST /api/payments/{orderId}/vnpay-url", "Tạo link thanh toán VNPay",
                "Chỉ dùng cho đơn `VNPAY` chưa thanh toán và chưa hết hạn. Copy `paymentUrl` mở bằng trình duyệt. "
                        + "Thanh toán lỗi có thể gọi lại để thử lại trước khi đơn hết hạn.");

        add("GET /api/payments/vnpay-return", "Trang kết quả sau khi thanh toán (VNPay chuyển trình duyệt về đây)",
                "**Không gọi tay.** Hệ thống kiểm tra chữ ký VNPay, nếu hợp lệ thì cập nhật đơn. Gọi lại nhiều lần vẫn an toàn.");

        add("GET /api/payments/vnpay-ipn", "IPN: VNPay báo kết quả cho server",
                "**Không gọi tay.** VNPay gọi thẳng vào server để báo kết quả. Trả `RspCode` theo quy định của VNPay.");

        // ======================= 11. ĐÁNH GIÁ =======================
        add("GET /api/products/{productId}/reviews", "Danh sách đánh giá của sản phẩm",
                "Có phân trang, mới nhất trước.");

        add("POST /api/reviews", "Đánh giá sản phẩm đã mua",
                "`orderItemId` là id dòng hàng trong đơn (lấy từ `items[].id` ở chi tiết đơn). "
                        + "Chỉ đánh giá được khi đơn đã `COMPLETED`, mỗi dòng hàng đánh giá một lần (lần 2 trả 409).",
                """
                        {
                          "orderItemId": 1,
                          "rating": 5,
                          "comment": "Áo mặc thoáng, đúng size"
                        }
                        """);

        // ======================= 12. YÊU THÍCH =======================
        add("GET /api/wishlist", "Danh sách sản phẩm yêu thích", "Có phân trang. Sản phẩm đã bị ẩn sẽ không hiện.");
        add("POST /api/wishlist/{productId}", "Thêm vào yêu thích",
                "Thêm lần 2 vẫn thành công, không tạo trùng. Trả 204.");
        add("DELETE /api/wishlist/{productId}", "Bỏ yêu thích", "Trả 204.");

        // ======================= 20. NHÂN VIÊN - SẢN PHẨM & DANH MỤC
        // =======================
        add("POST /api/staff/categories", "Tạo danh mục",
                "`parentId` để trống = danh mục gốc. Slug tự sinh từ tên.", """
                        {
                          "name": "Áo thun",
                          "parentId": 1
                        }
                        """);

        add("PUT /api/staff/categories/{id}", "Sửa danh mục",
                "Không đặt cha là chính nó hoặc con cháu của nó. Slug giữ nguyên.", """
                        {
                          "name": "Áo thun nam",
                          "parentId": 1
                        }
                        """);

        add("DELETE /api/staff/categories/{id}", "Xóa danh mục",
                "Không xóa được nếu còn danh mục con hoặc còn sản phẩm.");

        add("POST /api/staff/brands", "Tạo thương hiệu", "Tên thương hiệu không trùng (không phân biệt hoa thường).",
                """
                        {
                          "name": "Nike",
                          "logoUrl": "/uploads/nike.png"
                        }
                        """);

        add("PUT /api/staff/brands/{id}", "Sửa thương hiệu", "", """
                {
                  "name": "Nike",
                  "logoUrl": "/uploads/nike.png"
                }
                """);

        add("DELETE /api/staff/brands/{id}", "Xóa thương hiệu", "Không xóa được nếu còn sản phẩm.");

        add("GET /api/staff/products", "Danh sách sản phẩm (gồm cả sản phẩm đã ẩn)", "Có lọc, sắp xếp, phân trang.");
        add("GET /api/staff/products/{id}", "Chi tiết sản phẩm theo id", "Thấy cả biến thể đã ngừng bán.");

        add("POST /api/staff/products", "Tạo sản phẩm kèm biến thể",
                "Mọi size cùng một giá (`price`). Cần ít nhất 1 biến thể. "
                        + "**Tồn kho ban đầu bằng 0**, nhập hàng bằng API trong nhóm \"Nhân viên - Kho\".",
                """
                        {
                          "name": "Áo thun Nike Dri-FIT Pro",
                          "description": "Áo chạy bộ thấm hút mồ hôi",
                          "categoryId": 1,
                          "brandId": 1,
                          "gender": "MEN",
                          "sportType": "Chạy bộ",
                          "price": 450000,
                          "variants": [
                            { "sku": "NK-PRO-BK-M", "size": "M", "color": "Đen" },
                            { "sku": "NK-PRO-BK-L", "size": "L", "color": "Đen" }
                          ]
                        }
                        """);

        add("PUT /api/staff/products/{id}", "Sửa thông tin sản phẩm",
                "Không sửa biến thể ở đây (bỏ qua `variants`). Slug giữ nguyên.", """
                        {
                          "name": "Áo thun Nike Dri-FIT Pro",
                          "description": "Áo chạy bộ thấm hút mồ hôi, form rộng",
                          "categoryId": 1,
                          "brandId": 1,
                          "gender": "MEN",
                          "sportType": "Chạy bộ",
                          "price": 490000
                        }
                        """);

        add("PUT /api/staff/products/{id}/active", "Ẩn hoặc hiện sản phẩm",
                "Sản phẩm **không xóa cứng** vì đã nằm trong đơn hàng cũ. Ẩn thì khách không thấy và không mua được.",
                """
                        {
                          "active": false
                        }
                        """);

        add("POST /api/staff/products/{id}/variants", "Thêm biến thể (size/màu)",
                "SKU không trùng, cặp (size, màu) không trùng trong cùng sản phẩm. Tồn kho ban đầu 0.", """
                        {
                          "sku": "NK-PRO-WH-M",
                          "size": "M",
                          "color": "Trắng"
                        }
                        """);

        add("PUT /api/staff/variants/{variantId}", "Sửa biến thể",
                "Không sửa tồn kho ở đây, tồn kho chỉ đổi qua nhóm \"Nhân viên - Kho\" để luôn có nhật ký.", """
                        {
                          "sku": "NK-PRO-WH-M",
                          "size": "M",
                          "color": "Trắng",
                          "active": true
                        }
                        """);

        add("POST /api/staff/products/{id}/images", "Upload ảnh sản phẩm",
                "Chọn file ở ô `file` (JPG, PNG hoặc WEBP, tối đa 5MB). Ảnh đầu tiên tự thành ảnh chính. "
                        + "Trả về `url` dạng `/uploads/xxx.jpg`, mở trực tiếp trên trình duyệt.");

        add("PUT /api/staff/products/{id}/images/{imageId}/main", "Đặt làm ảnh chính", "Trả 204.");
        add("DELETE /api/staff/products/{id}/images/{imageId}", "Xóa ảnh",
                "Xóa cả file. Xóa ảnh chính thì ảnh còn lại đầu tiên thành ảnh chính.");

        // ======================= 21. NHÂN VIÊN - KHO =======================
        add("POST /api/staff/inventory/import", "Nhập kho", "Cộng tồn kho và ghi nhật ký (lý do IMPORT).", """
                {
                  "variantId": 1,
                  "quantity": 20,
                  "note": "Nhập lô đầu tháng 10"
                }
                """);

        add("POST /api/staff/inventory/adjust", "Điều chỉnh tồn kho sau kiểm kê",
                "`delta` dương = tăng, âm = giảm, **bắt buộc ghi lý do**. Không cho tồn kho âm (trả 409).", """
                        {
                          "variantId": 1,
                          "delta": -2,
                          "note": "Kiểm kê: 2 cái bị lỗi"
                        }
                        """);

        add("GET /api/staff/inventory/variants/{variantId}/movements", "Lịch sử xuất nhập của một biến thể",
                "Mới nhất trước. `changeQty` dương = nhập vào, âm = xuất ra; `stockAfter` là tồn sau thay đổi.");

        add("GET /api/staff/inventory/low-stock", "Hàng sắp hết",
                "Các biến thể đang bán có tồn kho nhỏ hơn hoặc bằng `threshold`, ít nhất lên đầu.");

        // ======================= 22. NHÂN VIÊN - ĐƠN HÀNG =======================
        add("GET /api/staff/orders", "Danh sách mọi đơn hàng", "Lọc theo `status`, có phân trang.");
        add("GET /api/staff/orders/{id}", "Chi tiết một đơn hàng", "Xem được đơn của mọi khách.");

        add("PUT /api/staff/orders/{id}/status", "Đổi trạng thái đơn",
                "Đi đúng thứ tự: `PENDING → CONFIRMED → PACKING → SHIPPING → COMPLETED`. Nhảy cóc trả 400. "
                        + "Hủy (`CANCELLED`) chỉ khi chưa đóng gói, hủy xong tồn kho và mã giảm giá được hoàn lại. "
                        + "Đơn VNPay phải thanh toán xong mới xác nhận được. Đơn COD chuyển sang `COMPLETED` thì tự tính là đã thu tiền.",
                """
                        {
                          "status": "CONFIRMED",
                          "note": "Đã gọi xác nhận với khách"
                        }
                        """);

        add("PUT /api/staff/orders/{id}/refunded", "Đánh dấu đã hoàn tiền",
                "Dùng cho đơn đã hủy nhưng khách đã thanh toán. Làm sau khi bạn hoàn tiền thủ công trên cổng VNPay.");

        // ======================= 23. NHÂN VIÊN - ĐÁNH GIÁ =======================
        add("DELETE /api/staff/reviews/{id}", "Gỡ đánh giá vi phạm", "Điểm trung bình của sản phẩm được tính lại.");

        // ======================= 30. ADMIN - NGƯỜI DÙNG =======================
        add("GET /api/admin/users", "Danh sách người dùng", "Tìm theo email hoặc họ tên (`keyword`), có phân trang.");

        add("PUT /api/admin/users/{id}/status", "Khóa hoặc mở khóa tài khoản",
                "Tài khoản bị khóa mất quyền truy cập ngay lập tức. Không tự khóa chính mình.", """
                        {
                          "enabled": false
                        }
                        """);

        add("PUT /api/admin/users/{id}/role", "Cấp hoặc thu hồi quyền nhân viên",
                "Chỉ nhận `CUSTOMER` hoặc `STAFF`. Không cấp ADMIN qua API và không đổi vai trò của chính mình.", """
                        {
                          "role": "STAFF"
                        }
                        """);

        // ======================= 31. ADMIN - MÃ GIẢM GIÁ =======================
        add("GET /api/admin/coupons", "Danh sách mã giảm giá", "Có phân trang, mới nhất trước.");

        add("POST /api/admin/coupons", "Tạo mã giảm giá",
                "`discountType`: `PERCENT` (giảm theo %, có thể đặt trần `maxDiscount`) hoặc `FIXED` (giảm số tiền cố định). "
                        + "`usageLimit` để trống = không giới hạn tổng lượt. Mã được lưu in hoa.",
                """
                        {
                          "code": "HELLO20",
                          "discountType": "PERCENT",
                          "discountValue": 20,
                          "maxDiscount": 150000,
                          "minOrderAmount": 500000,
                          "usageLimit": 50,
                          "perUserLimit": 1,
                          "startDate": "2026-10-01T00:00:00",
                          "endDate": "2026-12-31T23:59:59",
                          "active": true
                        }
                        """);

        add("PUT /api/admin/coupons/{id}", "Sửa mã giảm giá", "Không đổi được mã (`code`) và số lượt đã dùng.", """
                {
                  "code": "HELLO20",
                  "discountType": "PERCENT",
                  "discountValue": 25,
                  "maxDiscount": 200000,
                  "minOrderAmount": 500000,
                  "usageLimit": 100,
                  "perUserLimit": 1,
                  "startDate": "2026-10-01T00:00:00",
                  "endDate": "2026-12-31T23:59:59",
                  "active": true
                }
                """);

        add("PUT /api/admin/coupons/{id}/active", "Bật hoặc tắt mã giảm giá", "", """
                {
                  "active": false
                }
                """);

        // ======================= 32. ADMIN - BÁO CÁO =======================
        add("GET /api/admin/reports/revenue", "Doanh thu theo ngày hoặc tháng",
                "Chỉ tính đơn đã `COMPLETED`, theo **ngày đơn hoàn tất**. Mặc định 30 ngày gần nhất, tối đa 366 ngày. "
                        + "`groupBy`: `day` hoặc `month`.");

        add("GET /api/admin/reports/order-status", "Số đơn theo trạng thái", "Đếm toàn bộ đơn từ trước đến nay.");
        add("GET /api/admin/reports/top-products", "Sản phẩm bán chạy",
                "Xếp theo số lượng bán, chỉ tính đơn đã hoàn tất.");
        add("GET /api/admin/reports/top-customers", "Khách mua nhiều nhất",
                "Xếp theo tổng tiền đã chi, chỉ tính đơn đã hoàn tất.");
    }
}