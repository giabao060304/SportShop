package com.sportshop.common.config;

import com.sportshop.user.security.CurrentUser;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.DateTimeSchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.models.GroupedOpenApi;
import org.springdoc.core.utils.SpringDocUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static java.util.Map.entry;

@Configuration
public class OpenApiConfig {

    static {
        // CurrentUser do Spring Security tiêm vào (@AuthenticationPrincipal), không
        // phải dữ liệu client gửi,
        // nên không được hiện trong tài liệu
        SpringDocUtils.getConfig().addRequestWrapperToIgnore(CurrentUser.class);
    }

    private static final String SCHEME = "bearerAuth";

    @Value("${app.public-url:http://localhost:8080}")
    private String publicUrl;

    // ======================= Thông tin chung =======================

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Sport Shop API")
                        .version("1.0.0")
                        .description(
                                """
                                        API cho web bán quần áo thể thao (1 shop).

                                        ### Bắt đầu nhanh
                                        1. Gọi **POST /api/auth/login** (hoặc đăng ký rồi đăng nhập).
                                        2. Copy giá trị `token` trong kết quả.
                                        3. Bấm nút **Authorize** ở góc trên bên phải, dán token vào ô Value (không gõ chữ Bearer), bấm Authorize.
                                        4. Từ giờ mọi API có ổ khóa đều dùng được. Token hết hạn sau 24 giờ.

                                        ### Vai trò
                                        - **CUSTOMER**: khách hàng, mua hàng, đánh giá.
                                        - **STAFF**: nhân viên, quản lý sản phẩm, kho, đơn hàng (nhóm 20 đến 23).
                                        - **ADMIN**: quản trị, có mọi quyền của nhân viên và quản lý người dùng, mã giảm giá, báo cáo (nhóm 30 đến 32).

                                        ### Quy trình mua hàng
                                        Xem sản phẩm → thêm giỏ → thêm địa chỉ → (kiểm tra mã giảm giá) → đặt hàng
                                        → nếu chọn VNPAY: lấy link thanh toán trong 30 phút.

                                        ### Lỗi
                                        Mọi lỗi trả cùng một cấu trúc `ApiError`: `status`, `message`, `errors` (lỗi từng trường), `timestamp`.
                                        """)
                        .contact(new Contact().name("Sport Shop").email("admin@sportshop.local")))
                .servers(List.of(new Server().url(publicUrl).description("Máy chủ hiện tại")))
                .components(new Components().addSecuritySchemes(SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Dán token lấy từ POST /api/auth/login. Không cần gõ chữ Bearer.")));
    }

    // ======================= Các nhóm xem tài liệu (dropdown góc trên)
    // =======================

    @Bean
    public GroupedOpenApi allApis() {
        return GroupedOpenApi.builder().group("tat-ca").pathsToMatch("/api/**").build();
    }

    @Bean
    public GroupedOpenApi customerApis() {
        return GroupedOpenApi.builder().group("khach-hang").pathsToMatch(
                "/api/auth/**", "/api/users/**", "/api/shop-info", "/api/products/**", "/api/categories/**",
                "/api/brands/**", "/api/cart/**", "/api/coupons/**", "/api/orders/**", "/api/payments/**",
                "/api/reviews/**", "/api/wishlist/**").build();
    }

    @Bean
    public GroupedOpenApi staffApis() {
        return GroupedOpenApi.builder().group("nhan-vien").pathsToMatch("/api/staff/**").build();
    }

    @Bean
    public GroupedOpenApi adminApis() {
        return GroupedOpenApi.builder().group("quan-tri").pathsToMatch("/api/admin/**").build();
    }

    // ======================= Gắn mô tả vào từng API =======================

    @Bean
    public OpenApiCustomizer docsCustomizer() {
        return openApi -> {
            if (openApi.getComponents() == null)
                openApi.setComponents(new Components());
            openApi.getComponents().addSchemas("ApiError", apiErrorSchema());

            Set<String> usedTags = new TreeSet<>();
            if (openApi.getPaths() != null) {
                openApi.getPaths().forEach((path, item) -> item.readOperationsMap()
                        .forEach((method, op) -> customize(method.name(), path, op, usedTags)));
            }

            List<Tag> tags = new ArrayList<>();
            usedTags.forEach(t -> tags.add(new Tag().name(t).description(TAG_DESC.getOrDefault(t, ""))));
            openApi.setTags(tags);
        };
    }

    private void customize(String method, String path, Operation op, Set<String> usedTags) {
        String key = method + " " + path;
        OpenApiDocs.Doc doc = OpenApiDocs.DOCS.get(key);
        boolean isPublic = isPublic(method, path);

        // Nhóm
        String tag = tagOf(path);
        op.setTags(List.of(tag));
        usedTags.add(tag);

        // Tiêu đề và mô tả
        op.setSummary(doc != null ? doc.summary() : key);
        StringBuilder desc = new StringBuilder("**Quyền truy cập:** ").append(access(isPublic, path));
        if (doc != null && doc.description() != null && !doc.description().isBlank()) {
            desc.append("\n\n").append(doc.description());
        }
        op.setDescription(desc.toString());

        // Ổ khóa: chỉ API cần đăng nhập mới có
        op.setSecurity(isPublic ? List.of() : List.of(new SecurityRequirement().addList(SCHEME)));

        // Mô tả tham số
        if (op.getParameters() != null) {
            for (Parameter p : op.getParameters()) {
                if (p.getDescription() == null || p.getDescription().isBlank()) {
                    p.setDescription(paramDescription(path, p.getName()));
                }
            }
        }

        // JSON mẫu cho request body
        if (doc != null && doc.example() != null && op.getRequestBody() != null
                && op.getRequestBody().getContent() != null) {
            MediaType mt = op.getRequestBody().getContent().get("application/json");
            if (mt != null) {
                try {
                    mt.setExample(Json.mapper().readTree(doc.example()));
                } catch (Exception ignored) {
                    // ví dụ sai định dạng thì bỏ qua, không làm hỏng tài liệu
                }
            }
        }

        // Mô tả mã trả về
        if (op.getResponses() == null)
            op.setResponses(new ApiResponses());
        op.getResponses().forEach((code, r) -> {
            switch (code) {
                case "200" -> r.setDescription("Thành công");
                case "201" -> r.setDescription("Tạo thành công");
                case "204" -> r.setDescription("Thành công, không có nội dung trả về");
                default -> {
                }
            }
        });
        boolean hasInput = op.getRequestBody() != null
                || (op.getParameters() != null && !op.getParameters().isEmpty());
        if (hasInput)
            addError(op, "400", "Dữ liệu không hợp lệ hoặc vi phạm quy tắc nghiệp vụ");
        if (!isPublic)
            addError(op, "401", "Chưa đăng nhập hoặc token hết hạn");
        else if (LOGIN_PATHS.contains(path))
            addError(op, "401", "Sai thông tin đăng nhập");
        if (!isPublic && (path.startsWith("/api/staff") || path.startsWith("/api/admin"))) {
            addError(op, "403", "Không đủ quyền");
        }
        if (path.contains("{"))
            addError(op, "404", "Không tìm thấy dữ liệu");
        if (CONFLICT_KEYS.contains(key))
            addError(op, "409", "Xung đột dữ liệu (trùng lặp, hết hàng...)");
    }

    private void addError(Operation op, String code, String description) {
        if (op.getResponses().containsKey(code))
            return;
        op.getResponses().addApiResponse(code, new ApiResponse()
                .description(description)
                .content(new Content().addMediaType("application/json",
                        new MediaType().schema(new Schema<>().$ref("#/components/schemas/ApiError")))));
    }

    private Schema<?> apiErrorSchema() {
        return new ObjectSchema()
                .addProperty("status", new IntegerSchema().example(400))
                .addProperty("message", new StringSchema().example("Dữ liệu không hợp lệ"))
                .addProperty("errors", new ObjectSchema().additionalProperties(new StringSchema())
                        .description("Lỗi từng trường (chỉ có khi lỗi validation)")
                        .example(Map.of("email", "Email không hợp lệ")))
                .addProperty("timestamp", new DateTimeSchema());
    }

    // ======================= Quy tắc phân loại (khớp với SecurityConfig)
    // =======================

    /** Phải khớp SecurityConfig: API nào permitAll ở đó thì công khai ở đây. */
    private boolean isPublic(String method, String path) {
        if (path.startsWith("/api/auth/"))
            return true;
        if (path.equals("/api/payments/vnpay-return") || path.equals("/api/payments/vnpay-ipn"))
            return true;
        if (method.equals("GET")) {
            return path.equals("/api/shop-info") || path.startsWith("/api/products")
                    || path.startsWith("/api/categories") || path.startsWith("/api/brands");
        }
        return false;
    }

    private String access(boolean isPublic, String path) {
        if (isPublic)
            return "Công khai (không cần đăng nhập)";
        if (path.startsWith("/api/admin"))
            return "Chỉ ADMIN";
        if (path.startsWith("/api/staff"))
            return "STAFF hoặc ADMIN";
        return "Đã đăng nhập (mọi vai trò)";
    }

    private String tagOf(String path) {
        if (path.startsWith("/api/products") && path.endsWith("/reviews"))
            return "11. Đánh giá";
        return TAG_PREFIXES.stream()
                .filter(e -> path.startsWith(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst().orElse("99. Khác");
    }

    private String paramDescription(String path, String name) {
        if (path.equals("/api/products") && name.equals("size"))
            return "Kích cỡ áo/quần cần lọc (M, L, XL...)";
        return PARAMS.getOrDefault(name, "");
    }

    // Khớp theo thứ tự, mục cụ thể đứng trước
    private static final List<Map.Entry<String, String>> TAG_PREFIXES = List.of(
            entry("/api/auth", "01. Xác thực"),
            entry("/api/users/me/addresses", "03. Sổ địa chỉ"),
            entry("/api/users/me", "02. Tài khoản"),
            entry("/api/shop-info", "04. Thông tin shop"),
            entry("/api/products", "05. Sản phẩm"),
            entry("/api/categories", "06. Danh mục và thương hiệu"),
            entry("/api/brands", "06. Danh mục và thương hiệu"),
            entry("/api/cart", "07. Giỏ hàng"),
            entry("/api/coupons", "08. Mã giảm giá"),
            entry("/api/orders", "09. Đặt hàng"),
            entry("/api/payments", "10. Thanh toán VNPay"),
            entry("/api/reviews", "11. Đánh giá"),
            entry("/api/wishlist", "12. Yêu thích"),
            entry("/api/staff/inventory", "21. Nhân viên - Kho"),
            entry("/api/staff/orders", "22. Nhân viên - Đơn hàng"),
            entry("/api/staff/reviews", "23. Nhân viên - Đánh giá"),
            entry("/api/staff", "20. Nhân viên - Sản phẩm và danh mục"),
            entry("/api/admin/users", "30. Admin - Người dùng"),
            entry("/api/admin/coupons", "31. Admin - Mã giảm giá"),
            entry("/api/admin/reports", "32. Admin - Báo cáo"));

    private static final Map<String, String> TAG_DESC = Map.ofEntries(
            entry("01. Xác thực", "Đăng ký, đăng nhập (email và Google), quên mật khẩu bằng OTP. Không cần token."),
            entry("02. Tài khoản", "Hồ sơ cá nhân và đổi mật khẩu."),
            entry("03. Sổ địa chỉ", "Địa chỉ giao hàng của khách. Khi đặt hàng, địa chỉ được sao chép vào đơn."),
            entry("04. Thông tin shop", "Tên, số điện thoại (để khách liên hệ đổi trả) và phí ship."),
            entry("05. Sản phẩm", "Xem, tìm kiếm, lọc sản phẩm. Công khai."),
            entry("06. Danh mục và thương hiệu", "Cây danh mục và thương hiệu. Công khai."),
            entry("07. Giỏ hàng", "Giỏ hàng của khách. Không giữ chỗ tồn kho."),
            entry("08. Mã giảm giá", "Kiểm tra mã trước khi đặt hàng."),
            entry("09. Đặt hàng", "Đặt hàng, xem lịch sử, hủy đơn. Bắt buộc đăng nhập."),
            entry("10. Thanh toán VNPay",
                    "Tạo link thanh toán và nhận kết quả từ VNPay. Đơn VNPay hết hạn sau 30 phút."),
            entry("11. Đánh giá", "Đánh giá sản phẩm đã mua và nhận hàng."),
            entry("12. Yêu thích", "Danh sách sản phẩm yêu thích."),
            entry("20. Nhân viên - Sản phẩm và danh mục", "Quản lý danh mục, thương hiệu, sản phẩm, biến thể, ảnh."),
            entry("21. Nhân viên - Kho",
                    "Nhập kho, điều chỉnh, lịch sử xuất nhập, hàng sắp hết. Mọi thay đổi tồn kho đều ghi nhật ký."),
            entry("22. Nhân viên - Đơn hàng",
                    "Xử lý đơn: xác nhận, đóng gói, giao, hoàn tất, hủy, đánh dấu hoàn tiền."),
            entry("23. Nhân viên - Đánh giá", "Gỡ đánh giá vi phạm."),
            entry("30. Admin - Người dùng", "Danh sách, khóa tài khoản, cấp quyền nhân viên."),
            entry("31. Admin - Mã giảm giá", "Tạo và quản lý mã giảm giá."),
            entry("32. Admin - Báo cáo", "Doanh thu, đơn theo trạng thái, sản phẩm bán chạy, khách mua nhiều."));

    private static final Map<String, String> PARAMS = Map.ofEntries(
            entry("keyword", "Từ khóa tìm kiếm"),
            entry("categoryId", "Id danh mục (gồm cả danh mục con)"),
            entry("brandId", "Id thương hiệu"),
            entry("gender", "Giới tính: MEN, WOMEN, UNISEX, KIDS"),
            entry("sportType", "Môn thể thao, ví dụ: Chạy bộ"),
            entry("minPrice", "Giá thấp nhất (VNĐ)"),
            entry("maxPrice", "Giá cao nhất (VNĐ)"),
            entry("color", "Màu cần lọc, ví dụ: Đen"),
            entry("sort", "Sắp xếp: newest, price_asc, price_desc, name, rating"),
            entry("page", "Số trang, bắt đầu từ 0"),
            entry("size", "Số phần tử mỗi trang"),
            entry("limit", "Số sản phẩm mỗi trang (tối đa 50)"),
            entry("status", "Lọc theo trạng thái đơn: PENDING, CONFIRMED, PACKING, SHIPPING, COMPLETED, CANCELLED"),
            entry("threshold", "Ngưỡng tồn kho: lấy biến thể có tồn nhỏ hơn hoặc bằng số này"),
            entry("from", "Từ ngày (định dạng yyyy-MM-dd). Mặc định: 30 ngày trước"),
            entry("to", "Đến hết ngày (định dạng yyyy-MM-dd). Mặc định: hôm nay"),
            entry("groupBy", "Gom theo: day hoặc month"),
            entry("main", "true = đặt làm ảnh chính"),
            entry("id", "Id của đối tượng cần thao tác"),
            entry("slug", "Đường dẫn thân thiện của sản phẩm"),
            entry("productId", "Id sản phẩm"),
            entry("variantId", "Id biến thể (size + màu)"),
            entry("itemId", "Id dòng trong giỏ hàng"),
            entry("orderId", "Id đơn hàng"),
            entry("imageId", "Id ảnh"),
            entry("params", "Toàn bộ tham số vnp_* do VNPay trả về (không nhập tay)"));

    private static final Set<String> LOGIN_PATHS = Set.of("/api/auth/login", "/api/auth/google");

    private static final Set<String> CONFLICT_KEYS = Set.of(
            "POST /api/auth/register", "POST /api/cart/items", "PUT /api/cart/items/{itemId}",
            "POST /api/orders", "POST /api/reviews", "POST /api/staff/products",
            "POST /api/staff/products/{id}/variants", "PUT /api/staff/variants/{variantId}",
            "POST /api/staff/brands", "PUT /api/staff/brands/{id}", "POST /api/staff/inventory/adjust",
            "POST /api/admin/coupons");
}