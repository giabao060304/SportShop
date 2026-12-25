package com.sportshop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sportshop.common.util.SlugUtil;
import com.sportshop.order.entity.OrderStatus;
import com.sportshop.order.service.OrderExpirationJob;
import com.sportshop.payment.gateway.VnPayGateway;
import com.sportshop.user.service.MailService;
import java.math.BigDecimal;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

import static com.sportshop.order.entity.OrderStatus.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Toàn bộ test của dự án sportshop trong 1 file: lớp ngoài chứa hạ tầng
 * (Postgres, MockMvc, hàm hỗ trợ),
 * mỗi module là một lớp @Nested bên trong.
 */

@SpringBootTest(classes = SportshopApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class SportshopAllTests {

    protected static final String ADMIN_EMAIL = "admin@sportshop.local";
    protected static final String ADMIN_PASSWORD = "Admin@12345";

    private static final boolean EXTERNAL_DB = System.getenv("TEST_DB_URL") != null;
    private static PostgreSQLContainer<?> postgres;

    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")); // giống SportshopApplication.main
        if (!EXTERNAL_DB) {
            postgres = new PostgreSQLContainer<>("postgres:16");
            postgres.start(); // dùng chung cho mọi lớp test
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", () -> EXTERNAL_DB ? System.getenv("TEST_DB_URL") : postgres.getJdbcUrl());
        r.add("spring.datasource.username", () -> EXTERNAL_DB ? System.getenv("TEST_DB_USER") : postgres.getUsername());
        r.add("spring.datasource.password",
                () -> EXTERNAL_DB ? System.getenv("TEST_DB_PASSWORD") : postgres.getPassword());
    }

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper om;
    @Autowired
    protected JdbcTemplate jdbc;

    @MockitoBean
    protected MailService mailService; // không gửi mail thật, và bắt được mã OTP

    protected record Session(long id, String email, String token) {
    }

    protected record Buyer(long id, String email, String token, long addressId) {
    }

    protected record Prod(long id, String slug, String name, long categoryId, List<Long> variants) {
    }

    // ======================= Dọn dữ liệu trước mỗi test =======================

    @BeforeEach
    void resetDatabase() {
        jdbc.execute("""
                TRUNCATE TABLE order_status_history, payments, coupon_usages, order_items, orders,
                    cart_items, carts, reviews, wishlists, stock_movements, product_images,
                    product_variants, products, brands, categories, coupons, addresses, password_reset_otps
                RESTART IDENTITY CASCADE
                """);
        jdbc.update("DELETE FROM users WHERE role <> 'ADMIN'");
        jdbc.update("UPDATE users SET enabled = TRUE WHERE role = 'ADMIN'");
        jdbc.update("UPDATE settings SET setting_value = '30000'   WHERE setting_key = 'SHIPPING_FEE'");
        jdbc.update("UPDATE settings SET setting_value = '1000000' WHERE setting_key = 'FREE_SHIP_THRESHOLD'");
        jdbc.update("UPDATE settings SET setting_value = '30'      WHERE setting_key = 'PAYMENT_TIMEOUT_MINUTES'");
        reset(mailService);
    }

    // ======================= Gọi API =======================

    protected MvcResult call(HttpMethod method, String url, String token, Object body) {
        try {
            MockHttpServletRequestBuilder rb = request(method, url).accept(MediaType.APPLICATION_JSON);
            if (token != null)
                rb.header("Authorization", "Bearer " + token);
            if (body != null)
                rb.contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(body));
            return mvc.perform(rb).andReturn();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    protected JsonNode json(MvcResult r) {
        try {
            String s = r.getResponse().getContentAsString(StandardCharsets.UTF_8);
            return s.isBlank() ? om.createObjectNode() : om.readTree(s);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    protected int status(MvcResult r) {
        return r.getResponse().getStatus();
    }

    /** Kiểm tra mã HTTP, sai thì in luôn nội dung lỗi để dễ tìm nguyên nhân. */
    protected JsonNode expect(int expected, MvcResult r) {
        assertThat(status(r)).as("HTTP status (body = %s)", json(r)).isEqualTo(expected);
        return json(r);
    }

    protected JsonNode get(String url, String token, int expected) {
        return expect(expected, call(HttpMethod.GET, url, token, null));
    }

    protected JsonNode post(String url, String token, Object body, int expected) {
        return expect(expected, call(HttpMethod.POST, url, token, body));
    }

    protected JsonNode put(String url, String token, Object body, int expected) {
        return expect(expected, call(HttpMethod.PUT, url, token, body));
    }

    protected JsonNode delete(String url, String token, int expected) {
        return expect(expected, call(HttpMethod.DELETE, url, token, null));
    }

    // ======================= Dữ liệu mẫu =======================

    protected String adminToken() {
        return post("/api/auth/login", null, Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASSWORD), 200)
                .get("token").asText();
    }

    protected long userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    protected Session newCustomer() {
        String email = "u" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        JsonNode r = post("/api/auth/register", null, Map.of("email", email, "password", "12345678",
                "fullName", "Khách Test", "phone", "0901234567"), 201);
        return new Session(r.at("/user/id").asLong(), email, r.get("token").asText());
    }

    protected long newAddress(String token) {
        return post("/api/users/me/addresses", token, Map.of("receiverName", "Trần Văn An", "phone", "0901234567",
                "province", "Hà Nội", "district", "Cầu Giấy", "ward", "Dịch Vọng",
                "street", "12 Trần Thái Tông", "defaultAddress", true), 201).get("id").asLong();
    }

    protected Buyer newBuyer() {
        Session s = newCustomer();
        return new Buyer(s.id(), s.email(), s.token(), newAddress(s.token()));
    }

    protected long category(String admin, String name, Long parentId) {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("parentId", parentId);
        return post("/api/staff/categories", admin, body, 201).get("id").asLong();
    }

    /**
     * variantSpecs có dạng "M/Đen", "L/Trắng". Tồn kho ban đầu của mọi biến thể là
     * 0.
     */
    protected Prod createProduct(String admin, String name, long price, Long categoryId, String... variantSpecs) {
        long cat = categoryId != null ? categoryId
                : category(admin, "Danh mục " + UUID.randomUUID().toString().substring(0, 6), null);
        List<Map<String, String>> variants = new ArrayList<>();
        for (String spec : variantSpecs) {
            String[] sc = spec.split("/");
            variants.add(Map.of("sku", "SKU-" + UUID.randomUUID().toString().substring(0, 10),
                    "size", sc[0], "color", sc[1]));
        }
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", "Mô tả " + name);
        body.put("categoryId", cat);
        body.put("gender", "MEN");
        body.put("sportType", "Chạy bộ");
        body.put("price", price);
        body.put("variants", variants);

        JsonNode r = post("/api/staff/products", admin, body, 201);
        List<Long> ids = new ArrayList<>();
        r.get("variants").forEach(v -> ids.add(v.get("id").asLong()));
        return new Prod(r.get("id").asLong(), r.get("slug").asText(), name, cat, ids);
    }

    protected void setPrice(String admin, Prod p, long price) {
        put("/api/staff/products/" + p.id(), admin, Map.of("name", p.name(), "categoryId", p.categoryId(),
                "gender", "MEN", "price", price), 200);
    }

    protected void stock(String admin, long variantId, int qty) {
        post("/api/staff/inventory/import", admin, Map.of("variantId", variantId, "quantity", qty, "note", "test"),
                200);
    }

    protected int stockOf(long variantId) {
        return jdbc.queryForObject("SELECT stock_quantity FROM product_variants WHERE id = ?", Integer.class,
                variantId);
    }

    protected void addToCart(String token, long variantId, int qty) {
        post("/api/cart/items", token, Map.of("variantId", variantId, "quantity", qty), 200);
    }

    protected MvcResult placeRaw(Buyer b, String method, String coupon) {
        Map<String, Object> body = new HashMap<>();
        body.put("addressId", b.addressId());
        body.put("paymentMethod", method);
        if (coupon != null)
            body.put("couponCode", coupon);
        return call(HttpMethod.POST, "/api/orders", b.token(), body);
    }

    protected JsonNode placeOrder(Buyer b, String method, String coupon, int expected) {
        return expect(expected, placeRaw(b, method, coupon));
    }

    protected JsonNode placeCod(Buyer b) {
        return placeOrder(b, "COD", null, 201);
    }

    protected void setStatus(String admin, long orderId, String status, int expected) {
        put("/api/staff/orders/" + orderId + "/status", admin, Map.of("status", status), expected);
    }

    /** Đưa đơn đi hết vòng đời tới COMPLETED. */
    protected void complete(String admin, long orderId) {
        for (String s : List.of("CONFIRMED", "PACKING", "READY_TO_SHIP"))
            setStatus(admin, orderId, s, 200);
        String url = "/api/staff/orders/" + orderId + "/status";
        put(url, admin, Map.of("status", "SHIPPING", "note", "Mã vận đơn TEST-" + orderId), 200);
        put(url, admin, Map.of("status", "COMPLETED", "note", "Đã giao cho người nhận"), 200);
    }

    protected Map<String, Object> couponBody(String code, String type, long value) {
        Map<String, Object> b = new HashMap<>();
        b.put("code", code);
        b.put("discountType", type);
        b.put("discountValue", value);
        b.put("maxDiscount", null);
        b.put("minOrderAmount", 0);
        b.put("usageLimit", null);
        b.put("perUserLimit", 1);
        b.put("startDate", LocalDateTime.now().minusDays(1).withNano(0).toString());
        b.put("endDate", LocalDateTime.now().plusDays(30).withNano(0).toString());
        b.put("active", true);
        return b;
    }

    protected long createCoupon(String admin, Map<String, Object> body) {
        return post("/api/admin/coupons", admin, body, 201).get("id").asLong();
    }

    /** Làm đơn quá hạn thanh toán (đẩy expires_at về quá khứ). */
    protected void forceExpire(long orderId) {
        jdbc.update("UPDATE orders SET expires_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusMinutes(5)), orderId);
    }

    protected long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    /**
     * BẤT BIẾN: tồn kho của mọi biến thể phải bằng tổng nhật ký xuất nhập. Lệch
     * nghĩa là có thay đổi kho không qua StockService.
     */
    protected void assertLedgerConsistent() {
        assertThat(
                count("""
                        SELECT COUNT(*) FROM product_variants v
                        WHERE v.stock_quantity <> COALESCE((SELECT SUM(m.change_qty) FROM stock_movements m WHERE m.variant_id = v.id), 0)
                        """))
                .as("Số biến thể có tồn kho lệch nhật ký").isZero();
    }

    /**
     * Chạy các việc cùng một lúc (chờ đủ người rồi mới "xuất phát") và trả kết quả
     * theo thứ tự.
     */
    protected <T> List<T> parallel(List<Callable<T>> tasks) {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> t : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return t.call();
                }));
            }
            ready.await();
            go.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures)
                results.add(f.get(90, TimeUnit.SECONDS));
            return results;
        } catch (Exception e) {
            throw new RuntimeException(e);
        } finally {
            pool.shutdownNow();
        }
    }

    // ======================= CartIT.java =======================
    @Nested
    class CartIT {

        String admin;
        Prod p;
        long v1;
        long v2;

        @BeforeEach
        void init() {
            admin = adminToken();
            p = createProduct(admin, "Áo giỏ", 450000, null, "M/Đen", "L/Đen");
            v1 = p.variants().get(0);
            v2 = p.variants().get(1);
            stock(admin, v1, 5); // v2 không có hàng
        }

        @Test
        void themTrungBienThe_congDon_tinhDungTien() {
            Session u = newCustomer();
            addToCart(u.token(), v1, 2);
            addToCart(u.token(), v1, 1);

            JsonNode cart = get("/api/cart", u.token(), 200);
            assertThat(cart.get("items")).hasSize(1);
            assertThat(cart.at("/items/0/quantity").asInt()).isEqualTo(3);
            assertThat(cart.get("totalQuantity").asInt()).isEqualTo(3);
            assertThat(cart.get("subtotal").asLong()).isEqualTo(1_350_000);
        }

        @Test
        void vuotTonKho_409_vaCongDonCungKhongDuocVuot() {
            Session u = newCustomer();
            post("/api/cart/items", u.token(), Map.of("variantId", v2, "quantity", 1), 409); // hết hàng
            post("/api/cart/items", u.token(), Map.of("variantId", v1, "quantity", 6), 409); // chỉ còn 5
            addToCart(u.token(), v1, 4);
            post("/api/cart/items", u.token(), Map.of("variantId", v1, "quantity", 2), 409); // 4 + 2 > 5
            assertThat(get("/api/cart", u.token(), 200).at("/items/0/quantity").asInt()).isEqualTo(4);
        }

        @Test
        void soLuongSai_400() {
            String t = newCustomer().token();
            post("/api/cart/items", t, Map.of("variantId", v1, "quantity", 0), 400);
            post("/api/cart/items", t, Map.of("variantId", v1, "quantity", 100), 400);
            post("/api/cart/items", t, Map.of("variantId", 999999, "quantity", 1), 404);
        }

        @Test
        void bienTheNgungBan_khongThemDuoc() {
            put("/api/staff/variants/" + v1, admin,
                    Map.of("sku", "SKU-OFF", "size", "M", "color", "Đen", "active", false),
                    200);
            post("/api/cart/items", newCustomer().token(), Map.of("variantId", v1, "quantity", 1), 400);
        }

        @Test
        void doiSoLuongVaXoa() {
            Session u = newCustomer();
            addToCart(u.token(), v1, 1);
            long itemId = get("/api/cart", u.token(), 200).at("/items/0/itemId").asLong();

            put("/api/cart/items/" + itemId, u.token(), Map.of("quantity", 4), 200);
            put("/api/cart/items/" + itemId, u.token(), Map.of("quantity", 6), 409);
            assertThat(get("/api/cart", u.token(), 200).at("/items/0/quantity").asInt()).isEqualTo(4);

            assertThat(delete("/api/cart/items/" + itemId, u.token(), 200).get("items")).isEmpty();
        }

        @Test
        void khongSuaXoaDuocGioCuaNguoiKhac_404() {
            Session a = newCustomer();
            Session b = newCustomer();
            addToCart(a.token(), v1, 1);
            long itemOfA = get("/api/cart", a.token(), 200).at("/items/0/itemId").asLong();
            addToCart(b.token(), v1, 1); // b có giỏ riêng

            put("/api/cart/items/" + itemOfA, b.token(), Map.of("quantity", 3), 404);
            delete("/api/cart/items/" + itemOfA, b.token(), 404);
            assertThat(get("/api/cart", a.token(), 200).at("/items/0/quantity").asInt()).isEqualTo(1);
        }

        @Test
        void gioLayGiaHienTai_vaCanhBaoKhiKhoGiamDuoiSoLuong() {
            Session u = newCustomer();
            addToCart(u.token(), v1, 3);

            setPrice(admin, p, 500000);
            assertThat(get("/api/cart", u.token(), 200).get("subtotal").asLong()).isEqualTo(1_500_000); // giá mới

            post("/api/staff/inventory/adjust", admin, Map.of("variantId", v1, "delta", -4, "note", "kiểm kê"), 200); // còn
                                                                                                                      // 1
                                                                                                                      // <
                                                                                                                      // 3
            JsonNode cart = get("/api/cart", u.token(), 200);
            assertThat(cart.at("/items/0/available").asBoolean()).isFalse();
            assertThat(cart.get("hasUnavailableItems").asBoolean()).isTrue();
        }

        @Test
        void xoaCaGio_204() {
            Session u = newCustomer();
            addToCart(u.token(), v1, 1);
            delete("/api/cart", u.token(), 204);
            assertThat(get("/api/cart", u.token(), 200).get("items")).isEmpty();
        }
    }

    // ======================= SlugUtilTest.java =======================
    @Nested
    class SlugUtilTest {

        @Test
        void boDauTiengViet() {
            assertThat(SlugUtil.slugify("Áo thun Nike Dri-FIT")).isEqualTo("ao-thun-nike-dri-fit");
            assertThat(SlugUtil.slugify("Đồ chạy bộ!!")).isEqualTo("do-chay-bo");
        }

        @Test
        void chuoiRong_traVeMacDinh() {
            assertThat(SlugUtil.slugify("???")).isEqualTo("item");
            assertThat(SlugUtil.slugify(null)).isEqualTo("item");
        }
    }

    // ======================= InventoryIT.java =======================
    @Nested
    class InventoryIT {

        String admin;
        Prod p;
        long v;

        @BeforeEach
        void init() {
            admin = adminToken();
            p = createProduct(admin, "Áo kho", 100000, null, "M/Đen");
            v = p.variants().get(0);
        }

        @Test
        void nhapKhoVaDieuChinh_ghiNhatKyDungThuTuVaTonSauMoiLan() {
            assertThat(post("/api/staff/inventory/import", admin,
                    Map.of("variantId", v, "quantity", 20, "note", "Nhập lô đầu"), 200)
                    .get("stockQuantity").asInt()).isEqualTo(20);
            assertThat(
                    post("/api/staff/inventory/adjust", admin, Map.of("variantId", v, "delta", -2, "note", "2 cái lỗi"),
                            200)
                            .get("stockQuantity").asInt())
                    .isEqualTo(18);

            JsonNode log = get("/api/staff/inventory/variants/" + v + "/movements", admin, 200);
            assertThat(log.get("content")).hasSize(2);
            assertThat(log.at("/content/0/reason").asText()).isEqualTo("ADJUST"); // mới nhất đứng đầu
            assertThat(log.at("/content/0/changeQty").asInt()).isEqualTo(-2);
            assertThat(log.at("/content/0/stockAfter").asInt()).isEqualTo(18);
            assertThat(log.at("/content/1/reason").asText()).isEqualTo("IMPORT");
            assertLedgerConsistent();
        }

        @Test
        void dieuChinhLamTonAm_409_tonKhongDoi() {
            stock(admin, v, 3);
            post("/api/staff/inventory/adjust", admin, Map.of("variantId", v, "delta", -4, "note", "sai"), 409);
            assertThat(stockOf(v)).isEqualTo(3);
            assertLedgerConsistent();
        }

        @Test
        void duLieuSai_400Hoac404() {
            post("/api/staff/inventory/import", admin, Map.of("variantId", v, "quantity", 0, "note", "x"), 400);
            post("/api/staff/inventory/import", admin, Map.of("variantId", v, "quantity", -5, "note", "x"), 400);
            post("/api/staff/inventory/adjust", admin, Map.of("variantId", v, "delta", 0, "note", "x"), 400);
            post("/api/staff/inventory/adjust", admin, Map.of("variantId", v, "delta", 5), 400); // thiếu lý do
            post("/api/staff/inventory/import", admin, Map.of("variantId", 999999, "quantity", 5, "note", "x"), 404);
        }

        @Test
        void hangSapHet_chiGomBienTheDangBanCoTonDuoiNguong() {
            Prod other = createProduct(admin, "Áo nhiều hàng", 100000, null, "M/Đen");
            stock(admin, v, 3);
            stock(admin, other.variants().get(0), 50);

            JsonNode low = get("/api/staff/inventory/low-stock?threshold=5", admin, 200);
            assertThat(low).hasSize(1);
            assertThat(low.get(0).get("variantId").asLong()).isEqualTo(v);

            put("/api/staff/products/" + p.id() + "/active", admin, Map.of("active", false), 200);
            assertThat(get("/api/staff/inventory/low-stock?threshold=5", admin, 200)).isEmpty(); // sản phẩm đã ẩn thì
                                                                                                 // không
                                                                                                 // báo
        }
    }

    // ======================= ConcurrencyIT.java =======================
    @Nested
    class ConcurrencyIT {

        String admin;

        @BeforeEach
        void init() {
            admin = adminToken();
        }

        private long countOf(List<Integer> codes, int code) {
            return codes.stream().filter(c -> c == code).count();
        }

        private List<Callable<Integer>> placeTasks(List<Buyer> buyers, String coupon) {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (Buyer b : buyers)
                tasks.add(() -> status(placeRaw(b, "COD", coupon)));
            return tasks;
        }

        @Test
        void conDungMotCai_haiMuoiNguoiCungMua_chiMotNguoiThanhCong() {
            Prod p = createProduct(admin, "Cái cuối cùng", 450_000, null, "M/Đen");
            long v = p.variants().get(0);
            stock(admin, v, 1);

            List<Buyer> buyers = new ArrayList<>();
            for (int i = 0; i < 20; i++) {
                Buyer b = newBuyer();
                addToCart(b.token(), v, 1);
                buyers.add(b);
            }

            List<Integer> codes = parallel(placeTasks(buyers, null));

            assertThat(countOf(codes, 201)).isEqualTo(1);
            assertThat(countOf(codes, 409)).isEqualTo(19);
            assertThat(codes).doesNotContain(500);
            assertThat(stockOf(v)).isZero(); // không bao giờ âm
            assertThat(count("SELECT COUNT(*) FROM orders")).isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM cart_items")).isEqualTo(19); // 19 người thua giữ nguyên giỏ (đã hoàn
                                                                                // tác)
            assertLedgerConsistent();
        }

        @Test
        void kho10_taNguoiMoiNguoiMua2_dung5NguoiThanhCong() {
            Prod p = createProduct(admin, "Kho mười", 100_000, null, "M/Đen");
            long v = p.variants().get(0);
            stock(admin, v, 10);

            List<Buyer> buyers = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                Buyer b = newBuyer();
                addToCart(b.token(), v, 2);
                buyers.add(b);
            }

            List<Integer> codes = parallel(placeTasks(buyers, null));

            assertThat(countOf(codes, 201)).isEqualTo(5);
            assertThat(countOf(codes, 409)).isEqualTo(3);
            assertThat(stockOf(v)).isZero();
            assertLedgerConsistent();
        }

        @Test
        void muaNhieuSanPhamThuTuNguocNhau_khongDeadlock_moiDonThanhCong() {
            Prod p = createProduct(admin, "Hai biến thể", 100_000, null, "M/Đen", "L/Đen");
            long a = p.variants().get(0);
            long b2 = p.variants().get(1);
            stock(admin, a, 100);
            stock(admin, b2, 100);

            List<Buyer> buyers = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                Buyer b = newBuyer();
                if (i % 2 == 0) {
                    addToCart(b.token(), a, 1);
                    addToCart(b.token(), b2, 1);
                } else {
                    addToCart(b.token(), b2, 1);
                    addToCart(b.token(), a, 1);
                } // thêm theo thứ tự ngược lại
                buyers.add(b);
            }

            List<Integer> codes = parallel(placeTasks(buyers, null));

            assertThat(countOf(codes, 201)).isEqualTo(10);
            assertThat(stockOf(a)).isEqualTo(90);
            assertThat(stockOf(b2)).isEqualTo(90);
            assertLedgerConsistent();
        }

        @Test
        void maGiamGiaChiConMotLuot_muoiNguoiCungDung_chiMotDonDuocApDung() {
            var body = couponBody("CHIMOT", "FIXED", 10_000);
            body.put("usageLimit", 1);
            createCoupon(admin, body);
            Prod p = createProduct(admin, "Áo mã hạn lượt", 100_000, null, "M/Đen");
            long v = p.variants().get(0);
            stock(admin, v, 100);

            List<Buyer> buyers = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                Buyer b = newBuyer();
                addToCart(b.token(), v, 1);
                buyers.add(b);
            }

            List<Integer> codes = parallel(placeTasks(buyers, "CHIMOT"));

            assertThat(countOf(codes, 201)).isEqualTo(1);
            assertThat(codes).allMatch(c -> c == 201 || c == 400 || c == 409); // người thua bị từ chối, không có 500
            assertThat(count("SELECT used_count FROM coupons WHERE code = 'CHIMOT'")).isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM orders")).isEqualTo(1);
            assertThat(stockOf(v)).isEqualTo(99); // người thua không làm mất kho
            assertLedgerConsistent();
        }

        @Test
        void bamDatHangHaiLanCungLuc_chiTaoMotDon() {
            Prod p = createProduct(admin, "Áo bấm đúp", 100_000, null, "M/Đen");
            long v = p.variants().get(0);
            stock(admin, v, 10);
            Buyer b = newBuyer();
            addToCart(b.token(), v, 2);

            List<Integer> codes = parallel(placeTasks(List.of(b, b), null)); // cùng một người, cùng một giỏ

            assertThat(countOf(codes, 201)).isEqualTo(1);
            assertThat(countOf(codes, 400)).isEqualTo(1); // lần 2 thấy giỏ đã trống
            assertThat(count("SELECT COUNT(*) FROM orders")).isEqualTo(1);
            assertThat(stockOf(v)).isEqualTo(8); // chỉ trừ một lần
            assertLedgerConsistent();
        }

        @Test
        void huyDonNamLanCungLuc_khoChiDuocHoanMotLan() {
            Prod p = createProduct(admin, "Áo hủy đúp", 100_000, null, "M/Đen");
            long v = p.variants().get(0);
            stock(admin, v, 10);
            Buyer b = newBuyer();
            addToCart(b.token(), v, 3);
            long orderId = placeCod(b).get("id").asLong();
            assertThat(stockOf(v)).isEqualTo(7);

            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                tasks.add(() -> status(call(HttpMethod.PUT, "/api/orders/" + orderId + "/cancel", b.token(), null)));
            }
            List<Integer> codes = parallel(tasks);

            assertThat(countOf(codes, 204)).isEqualTo(1);
            assertThat(countOf(codes, 400)).isEqualTo(4);
            assertThat(stockOf(v)).isEqualTo(10); // +3 đúng một lần, không phải +15
            assertLedgerConsistent();
        }
    }

    // ======================= OrderIT.java =======================
    @Nested
    class OrderIT {

        @Autowired
        OrderExpirationJob expirationJob;

        String admin;

        @BeforeEach
        void init() {
            admin = adminToken();
        }

        private Prod product(long price, int stock) {
            Prod p = createProduct(admin, "Sản phẩm " + price + "-" + System.nanoTime(), price, null, "M/Đen");
            stock(admin, p.variants().get(0), stock);
            return p;
        }

        // ======================= Đặt hàng cơ bản =======================

        @Test
        void datHangCod_tinhTienDung_truKho_xoaGio_ghiLichSuVaNhatKy() {
            Prod p = product(450_000, 10);
            long v = p.variants().get(0);
            Buyer b = newBuyer();
            addToCart(b.token(), v, 2);

            JsonNode o = placeCod(b);

            assertThat(o.get("orderCode").asText()).matches("DH\\d{15}");
            assertThat(o.get("status").asText()).isEqualTo("PENDING");
            assertThat(o.get("paymentStatus").asText()).isEqualTo("UNPAID");
            assertThat(o.get("subtotal").asLong()).isEqualTo(900_000);
            assertThat(o.get("discountAmount").asLong()).isZero();
            assertThat(o.get("shippingFee").asLong()).isEqualTo(30_000); // dưới 1 triệu: tính phí ship
            assertThat(o.get("totalAmount").asLong()).isEqualTo(930_000);
            assertThat(o.path("expiresAt").isNull()).isTrue(); // COD không có hạn thanh toán
            assertThat(o.get("shippingAddress").asText()).isEqualTo("12 Trần Thái Tông, Dịch Vọng, Cầu Giấy, Hà Nội");

            assertThat(stockOf(v)).isEqualTo(8);
            assertThat(get("/api/cart", b.token(), 200).get("items")).isEmpty();
            assertThat(count("SELECT COUNT(*) FROM order_status_history WHERE order_id = ?", o.get("id").asLong()))
                    .isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM stock_movements WHERE reason = 'ORDER' AND change_qty = -2"))
                    .isEqualTo(1);
            assertLedgerConsistent();
        }

        @Test
        void phiShip_mienPhiTuMotTrieu_tinhSauGiamGia() {
            Buyer b1 = newBuyer();
            Prod exact = product(1_000_000, 5);
            addToCart(b1.token(), exact.variants().get(0), 1);
            assertThat(placeCod(b1).get("shippingFee").asLong()).isZero(); // đúng 1.000.000: miễn phí

            Buyer b2 = newBuyer();
            Prod below = product(999_999, 5);
            addToCart(b2.token(), below.variants().get(0), 1);
            assertThat(placeCod(b2).get("shippingFee").asLong()).isEqualTo(30_000); // thiếu 1 đồng: vẫn tính phí

            // 1.050.000 giảm 100.000 còn 950.000: quá ngưỡng ban đầu nhưng sau giảm thì
            // không còn miễn phí
            createCoupon(admin, couponBody("GIAM100K", "FIXED", 100_000));
            Buyer b3 = newBuyer();
            Prod big = product(1_050_000, 5);
            addToCart(b3.token(), big.variants().get(0), 1);
            JsonNode o = placeOrder(b3, "COD", "GIAM100K", 201);
            assertThat(o.get("shippingFee").asLong()).isEqualTo(30_000);
            assertThat(o.get("totalAmount").asLong()).isEqualTo(980_000);
        }

        @Test
        void phiShipDocTuBangCauHinh() {
            jdbc.update("UPDATE settings SET setting_value = '500000' WHERE setting_key = 'FREE_SHIP_THRESHOLD'");
            jdbc.update("UPDATE settings SET setting_value = '15000'  WHERE setting_key = 'SHIPPING_FEE'");
            Buyer b = newBuyer();
            Prod p = product(300_000, 5);
            addToCart(b.token(), p.variants().get(0), 1);
            assertThat(placeCod(b).get("shippingFee").asLong()).isEqualTo(15_000);
            assertThat(get("/api/shop-info", null, 200).get("shippingFee").asLong()).isEqualTo(15_000);
        }

        @Test
        void datHang_gioTrong400_diaChiNguoiKhac404_chuaDangNhap401() {
            Buyer b = newBuyer();
            placeOrder(b, "COD", null, 400); // giỏ trống

            Prod p = product(100_000, 5);
            addToCart(b.token(), p.variants().get(0), 1);
            Buyer other = newBuyer();
            post("/api/orders", b.token(), Map.of("addressId", other.addressId(), "paymentMethod", "COD"), 404);
            assertThat(stockOf(p.variants().get(0))).isEqualTo(5); // không bị trừ

            post("/api/orders", null, Map.of("addressId", 1, "paymentMethod", "COD"), 401);
            post("/api/orders", b.token(), Map.of("addressId", b.addressId()), 400); // thiếu phương thức thanh toán
        }

        // ======================= Giao dịch: tất cả hoặc không gì cả
        // =======================

        @Test
        void motSanPhamHetHangGiuaChung_toanBoDonBiHoanTac() {
            Prod p = createProduct(admin, "Áo hai biến thể", 100_000, null, "M/Đen", "L/Đen");
            long a = p.variants().get(0);
            long bVar = p.variants().get(1);
            stock(admin, a, 5);
            stock(admin, bVar, 5);
            createCoupon(admin, couponBody("ROLLBACK", "FIXED", 10_000));
            Buyer b = newBuyer();
            addToCart(b.token(), a, 1);
            addToCart(b.token(), bVar, 3);
            post("/api/staff/inventory/adjust", admin, Map.of("variantId", bVar, "delta", -4, "note", "kiểm kê"), 200); // B
                                                                                                                        // còn
                                                                                                                        // 1
                                                                                                                        // <
                                                                                                                        // 3

            placeOrder(b, "COD", "ROLLBACK", 409);

            assertThat(stockOf(a)).isEqualTo(5); // A đã được trừ rồi nhưng phải hoàn lại
            assertThat(stockOf(bVar)).isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM orders")).isZero();
            assertThat(count("SELECT used_count FROM coupons WHERE code = 'ROLLBACK'")).isZero();
            assertThat(get("/api/cart", b.token(), 200).get("items")).hasSize(2); // giỏ còn nguyên
            assertLedgerConsistent();
        }

        // ======================= Chụp lại giá và địa chỉ =======================

        @Test
        void doiGiaVaSuaDiaChiSauKhiDat_donCuKhongDoi() {
            Prod p = product(450_000, 5);
            Buyer b = newBuyer();
            addToCart(b.token(), p.variants().get(0), 1);
            long orderId = placeCod(b).get("id").asLong();

            setPrice(admin, p, 999_000);
            put("/api/users/me/addresses/" + b.addressId(), b.token(),
                    Map.of("receiverName", "Người khác", "phone", "0999999999", "province", "TP HCM",
                            "district", "Quận 1", "ward", "Bến Nghé", "street", "Địa chỉ mới", "defaultAddress", true),
                    200);

            JsonNode o = get("/api/orders/" + orderId, b.token(), 200);
            assertThat(o.at("/items/0/unitPrice").asLong()).isEqualTo(450_000);
            assertThat(o.get("receiverName").asText()).isEqualTo("Trần Văn An");
            assertThat(o.get("shippingAddress").asText()).contains("12 Trần Thái Tông").doesNotContain("Địa chỉ mới");
        }

        // ======================= Hủy đơn =======================

        @Test
        void khachHuyDon_hoanKho_hoanMa_khongHuyDuoc2Lan_khongHuyDonNguoiKhac() {
            createCoupon(admin, couponBody("HUY", "FIXED", 20_000));
            Prod p = product(200_000, 10);
            long v = p.variants().get(0);
            Buyer b = newBuyer();
            addToCart(b.token(), v, 3);
            long id = placeOrder(b, "COD", "HUY", 201).get("id").asLong();
            assertThat(stockOf(v)).isEqualTo(7);

            put("/api/orders/" + id + "/cancel", newBuyer().token(), null, 404); // đơn của người khác
            put("/api/orders/" + id + "/cancel", b.token(), null, 204);

            assertThat(stockOf(v)).isEqualTo(10);
            assertThat(count("SELECT used_count FROM coupons WHERE code = 'HUY'")).isZero();
            assertThat(get("/api/orders/" + id, b.token(), 200).get("status").asText()).isEqualTo("CANCELLED");

            put("/api/orders/" + id + "/cancel", b.token(), null, 400); // hủy lần 2
            assertThat(stockOf(v)).isEqualTo(10); // không cộng kho 2 lần
            assertLedgerConsistent();
        }

        @Test
        void khongHuyDuocKhiDaDongGoi() {
            Prod p = product(100_000, 5);
            Buyer b = newBuyer();
            addToCart(b.token(), p.variants().get(0), 1);
            long id = placeCod(b).get("id").asLong();

            setStatus(admin, id, "CONFIRMED", 200);
            setStatus(admin, id, "PACKING", 200);

            put("/api/orders/" + id + "/cancel", b.token(), null, 400);
            setStatus(admin, id, "CANCELLED", 400); // nhân viên cũng không hủy được
            assertThat(stockOf(p.variants().get(0))).isEqualTo(4);
        }

        // ======================= Vòng đời đơn =======================

        @Test
        void vongDoiDon_dungThuTu_nhayCocBi400_codTuDongDaThuTienKhiHoanTat() {
            Prod p = product(100_000, 5);
            Buyer b = newBuyer();
            addToCart(b.token(), p.variants().get(0), 1);
            long id = placeCod(b).get("id").asLong();

            setStatus(admin, id, "SHIPPING", 400); // PENDING -> SHIPPING
            setStatus(admin, id, "COMPLETED", 400);
            setStatus(admin, id, "PENDING", 400);

            complete(admin, id);

            JsonNode o = get("/api/orders/" + id, b.token(), 200);
            assertThat(o.get("status").asText()).isEqualTo("COMPLETED");
            assertThat(o.get("paymentStatus").asText()).isEqualTo("PAID"); // COD: thu tiền khi giao xong
            assertThat(count("SELECT COUNT(*) FROM order_status_history WHERE order_id = ?", id)).isEqualTo(6);

            setStatus(admin, id, "CANCELLED", 400); // trạng thái cuối không đổi được
        }

        @Test
        void vietQr_giuDungCauTrucVaChiChoChuDonXem() {
            Prod p = product(120_000, 5);
            Buyer buyer = newBuyer();
            addToCart(buyer.token(), p.variants().get(0), 2);
            JsonNode order = placeOrder(buyer, "BANK_TRANSFER", null, 201);
            long id = order.get("id").asLong();
            assertThat(order.path("expiresAt").isNull() || order.path("expiresAt").isMissingNode()).isTrue();
            String path = "/api/payments/" + id + "/vietqr";
            JsonNode qr = get(path, buyer.token(), 200);
            assertThat(qr.get("orderId").asLong()).isEqualTo(id);
            assertThat(qr.get("amount").asLong()).isEqualTo(270_000);
            assertThat(qr.get("transferContent").asText()).isEqualTo("SPORTSHOP" + id);
            assertThat(qr.get("paymentStatus").asText()).isEqualTo("UNPAID");
            assertThat(qr.get("bankName").asText()).isNotBlank();
            assertThat(qr.get("qrUrl").asText())
                    .contains(qr.get("bankBin").asText() + "-" + qr.get("bankAccount").asText())
                    .contains("amount=270000&addInfo=SPORTSHOP" + id);
            get(path, newBuyer().token(), 404);
            setStatus(admin, id, "CONFIRMED", 400);
        }

        @Test
        void donVnpay_coHanThanhToan_chuaTraTienKhongDuocXacNhan() {
            Prod p = product(100_000, 5);
            Buyer b = newBuyer();
            addToCart(b.token(), p.variants().get(0), 1);

            JsonNode o = placeOrder(b, "VNPAY", null, 201);
            assertThat(o.get("expiresAt").isNull()).isFalse();

            setStatus(admin, o.get("id").asLong(), "CONFIRMED", 400);
        }

        // ======================= Tự hủy đơn quá hạn =======================

        @Test
        void jobTuHuy_donVnpayQuaHan_hoanKho_donConHanVaDonCodKhongBiDung() {
            Prod p = product(100_000, 10);
            long v = p.variants().get(0);

            Buyer expired = newBuyer();
            addToCart(expired.token(), v, 2);
            long expiredId = placeOrder(expired, "VNPAY", null, 201).get("id").asLong();

            Buyer fresh = newBuyer();
            addToCart(fresh.token(), v, 1);
            long freshId = placeOrder(fresh, "VNPAY", null, 201).get("id").asLong();

            Buyer cod = newBuyer();
            addToCart(cod.token(), v, 1);
            long codId = placeCod(cod).get("id").asLong();

            forceExpire(expiredId);
            forceExpire(codId); // COD không có hạn nên không bao giờ bị hủy
            assertThat(stockOf(v)).isEqualTo(6);

            expirationJob.cancelExpiredOrders();
            expirationJob.cancelExpiredOrders(); // chạy lần 2: không được cộng kho thêm

            assertThat(statusOf(expiredId)).isEqualTo("CANCELLED");
            assertThat(statusOf(freshId)).isEqualTo("PENDING");
            assertThat(statusOf(codId)).isEqualTo("PENDING");
            assertThat(stockOf(v)).isEqualTo(8); // +2 đúng một lần
            assertLedgerConsistent();
        }

        private String statusOf(long orderId) {
            return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
        }

        // ======================= Xem đơn =======================

        @Test
        void khachChiThayDonCuaMinh_nhanVienThayTatCa_loc_phanTrang() {
            Prod p = product(100_000, 20);
            Buyer a = newBuyer();
            Buyer b = newBuyer();
            for (int i = 0; i < 3; i++) {
                addToCart(a.token(), p.variants().get(0), 1);
                placeCod(a);
            }
            addToCart(b.token(), p.variants().get(0), 1);
            long orderOfB = placeCod(b).get("id").asLong();

            assertThat(get("/api/orders", a.token(), 200).get("totalElements").asInt()).isEqualTo(3);
            get("/api/orders/" + orderOfB, a.token(), 404);

            JsonNode page = get("/api/orders?size=2&page=1", a.token(), 200);
            assertThat(page.get("content")).hasSize(1);
            assertThat(page.get("totalPages").asInt()).isEqualTo(2);

            assertThat(get("/api/orders?status=CANCELLED", a.token(), 200).get("totalElements").asInt()).isZero();
            assertThat(get("/api/staff/orders", admin, 200).get("totalElements").asInt()).isEqualTo(4);
            assertThat(get("/api/staff/orders?status=PENDING", admin, 200).get("totalElements").asInt()).isEqualTo(4);
            get("/api/staff/orders/" + orderOfB, admin, 200);
        }
    }

    // ======================= OrderStatusTest.java =======================
    @Nested
    class OrderStatusTest {

        @Test
        void donMoi_chiDuocXacNhanHoacHuy() {
            assertThat(PENDING.canTransitionTo(CONFIRMED)).isTrue();
            assertThat(PENDING.canTransitionTo(CANCELLED)).isTrue();
            assertThat(PENDING.canTransitionTo(SHIPPING)).isFalse(); // không nhảy cóc
            assertThat(PENDING.canTransitionTo(COMPLETED)).isFalse();
        }

        @Test
        void daDongGoi_khongDuocHuy() {
            assertThat(PACKING.canTransitionTo(CANCELLED)).isFalse();
            assertThat(SHIPPING.canTransitionTo(CANCELLED)).isFalse();
            assertThat(PACKING.canTransitionTo(SHIPPING)).isFalse();
            assertThat(PACKING.canTransitionTo(READY_TO_SHIP)).isTrue();
            assertThat(READY_TO_SHIP.canTransitionTo(CANCELLED)).isFalse();
            assertThat(READY_TO_SHIP.canTransitionTo(SHIPPING)).isTrue();
        }

        @Test
        void trangThaiCuoi_khongDoiDuoc() {
            for (OrderStatus next : OrderStatus.values()) {
                assertThat(CANCELLED.canTransitionTo(next)).isFalse();
                assertThat(DELIVERY_FAILED.canTransitionTo(next)).isFalse();
                assertThat(RETURNED.canTransitionTo(next)).isFalse();
                if (next != RETURNED)
                    assertThat(COMPLETED.canTransitionTo(next)).isFalse();
            }
        }
    }

    // ======================= PaymentIT.java =======================
    @Nested
    class PaymentIT {

        @Autowired
        OrderExpirationJob expirationJob;
        @Value("${app.vnpay.hash-secret}")
        String secret;

        String admin;

        @BeforeEach
        void init() {
            admin = adminToken();
        }

        // ---------- tiện ích mô phỏng VNPay ----------

        private record Pending(long orderId, long total, String payUrl, long variantId, Buyer buyer) {
        }

        private Pending pendingOrder(int qty) {
            Prod p = createProduct(admin, "Áo VNPay " + System.nanoTime(), 450_000, null, "M/Đen");
            long v = p.variants().get(0);
            stock(admin, v, 10);
            Buyer b = newBuyer();
            addToCart(b.token(), v, qty);
            JsonNode o = placeOrder(b, "VNPAY", null, 201);
            long id = o.get("id").asLong();
            String url = post("/api/payments/" + id + "/vnpay-url", b.token(), null, 200).get("paymentUrl").asText();
            return new Pending(id, o.get("totalAmount").asLong(), url, v, b);
        }

        private Map<String, String> parseUrl(String url) {
            Map<String, String> m = new LinkedHashMap<>();
            for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
                String[] kv = pair.split("=", 2);
                m.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
            return m;
        }

        private String sign(Map<String, String> params) {
            Map<String, String> sorted = new TreeMap<>();
            params.forEach((k, v) -> {
                if (k.startsWith("vnp_") && !k.equals("vnp_SecureHash") && v != null && !v.isEmpty())
                    sorted.put(k, v);
            });
            String data = sorted.entrySet().stream()
                    .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.US_ASCII) + "="
                            + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
                    .collect(Collectors.joining("&"));
            try {
                Mac mac = Mac.getInstance("HmacSHA512");
                mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
                return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        /** Dữ liệu VNPay gửi về, đã ký đúng. code "00" = thành công. */
        private Map<String, String> callback(String payUrl, String code, String txnNo, Long amountOverride) {
            Map<String, String> u = parseUrl(payUrl);
            Map<String, String> p = new LinkedHashMap<>();
            p.put("vnp_TmnCode", u.get("vnp_TmnCode"));
            p.put("vnp_TxnRef", u.get("vnp_TxnRef"));
            p.put("vnp_Amount", amountOverride != null ? String.valueOf(amountOverride) : u.get("vnp_Amount"));
            p.put("vnp_ResponseCode", code);
            p.put("vnp_TransactionStatus", code);
            p.put("vnp_TransactionNo", txnNo);
            p.put("vnp_BankCode", "NCB");
            p.put("vnp_PayDate", "20261023120000");
            p.put("vnp_SecureHash", sign(p));
            return p;
        }

        private MvcResult hit(String endpoint, Map<String, String> params) {
            try {
                MockHttpServletRequestBuilder rb = request(HttpMethod.GET, "/api/payments/" + endpoint)
                        .accept(MediaType.APPLICATION_JSON);
                params.forEach(rb::param);
                return mvc.perform(rb).andReturn();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        private String ipn(Map<String, String> params) {
            return json(hit("vnpay-ipn", params)).get("RspCode").asText();
        }

        private String payStatus(long orderId) {
            return jdbc.queryForObject("SELECT payment_status FROM orders WHERE id = ?", String.class, orderId);
        }

        private String orderStatus(long orderId) {
            return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
        }

        // ---------- tạo link ----------

        @Test
        void taoLink_coChuKy_soTienNhan100_vaKhongTaoChoTruongHopSai() {
            Pending p = pendingOrder(1);
            Map<String, String> q = parseUrl(p.payUrl());
            assertThat(q.get("vnp_SecureHash")).isNotBlank();
            assertThat(q.get("vnp_Amount")).isEqualTo(String.valueOf(p.total() * 100)); // 480.000đ -> 48.000.000

            // đơn COD
            Prod cp = createProduct(admin, "Áo COD", 100_000, null, "M/Đen");
            stock(admin, cp.variants().get(0), 5);
            Buyer cod = newBuyer();
            addToCart(cod.token(), cp.variants().get(0), 1);
            long codId = placeCod(cod).get("id").asLong();
            post("/api/payments/" + codId + "/vnpay-url", cod.token(), null, 400);

            // đơn người khác, chưa đăng nhập, đơn quá hạn
            post("/api/payments/" + p.orderId() + "/vnpay-url", newBuyer().token(), null, 404);
            post("/api/payments/" + p.orderId() + "/vnpay-url", null, null, 401);
            forceExpire(p.orderId());
            post("/api/payments/" + p.orderId() + "/vnpay-url", p.buyer().token(), null, 400);
        }

        // ---------- thanh toán thành công ----------

        @Test
        void thanhToanThanhCong_ipnVaReturnChiGhiNhanMotLan() {
            Pending p = pendingOrder(1);
            Map<String, String> cb = callback(p.payUrl(), "00", "14000001", null);

            assertThat(ipn(cb)).isEqualTo("00");
            assertThat(payStatus(p.orderId())).isEqualTo("PAID");
            assertThat(jdbc.queryForObject("SELECT status FROM payments WHERE order_id = ?", String.class, p.orderId()))
                    .isEqualTo("SUCCESS");
            assertThat(jdbc.queryForObject("SELECT transaction_code FROM payments WHERE order_id = ?", String.class,
                    p.orderId())).isEqualTo("14000001");
            assertThat(jdbc.queryForObject("SELECT gateway_response FROM payments WHERE order_id = ?", String.class,
                    p.orderId())).contains("vnp_TxnRef");

            // VNPay gọi lại IPN, rồi trình duyệt khách quay về: không ghi nhận lần nữa
            assertThat(ipn(cb)).isEqualTo("02");
            JsonNode back = json(hit("vnpay-return", cb));
            assertThat(back.get("success").asBoolean()).isTrue();
            assertThat(back.get("orderId").asLong()).isEqualTo(p.orderId());
            assertThat(
                    count("SELECT COUNT(*) FROM order_status_history WHERE order_id = ? AND note LIKE '%VNPay thành công%'",
                            p.orderId()))
                    .isEqualTo(1);

            setStatus(admin, p.orderId(), "CONFIRMED", 200); // đã trả tiền thì xác nhận được
        }

        @Test
        void nam_IpnDongThoi_chiMotLanDuocGhiNhan() {
            Pending p = pendingOrder(1);
            Map<String, String> cb = callback(p.payUrl(), "00", "14000002", null);

            List<Callable<String>> tasks = new ArrayList<>();
            for (int i = 0; i < 5; i++)
                tasks.add(() -> ipn(cb));
            List<String> results = parallel(tasks);

            assertThat(results.stream().filter("00"::equals).count()).isEqualTo(1);
            assertThat(results.stream().filter("02"::equals).count()).isEqualTo(4);
            assertThat(
                    count("SELECT COUNT(*) FROM order_status_history WHERE order_id = ? AND note LIKE '%VNPay thành công%'",
                            p.orderId()))
                    .isEqualTo(1);
        }

        // ---------- chống giả mạo ----------

        @Test
        void saiChuKy_khongCapNhatGiCaHaiBenIpnVaReturn() {
            Pending p = pendingOrder(1);
            Map<String, String> cb = callback(p.payUrl(), "00", "14000003", null);
            cb.put("vnp_Amount", "100"); // sửa số tiền sau khi ký

            assertThat(ipn(cb)).isEqualTo("97");
            assertThat(json(hit("vnpay-return", cb)).get("success").asBoolean()).isFalse();
            assertThat(payStatus(p.orderId())).isEqualTo("UNPAID");

            Map<String, String> noSig = callback(p.payUrl(), "00", "14000003", null);
            noSig.remove("vnp_SecureHash");
            assertThat(ipn(noSig)).isEqualTo("97");
        }

        @Test
        void chuKyDungNhungSoTienSai_RspCode04_khongGhiNhan() {
            Pending p = pendingOrder(1);
            Map<String, String> cb = callback(p.payUrl(), "00", "14000004", 100L); // tự ký với số tiền 1đ

            assertThat(ipn(cb)).isEqualTo("04");
            assertThat(payStatus(p.orderId())).isEqualTo("UNPAID");
        }

        @Test
        void maGiaoDichLaHoacKhongPhaiSo() {
            Pending p = pendingOrder(1);
            Map<String, String> unknown = callback(p.payUrl(), "00", "1", null);
            unknown.put("vnp_TxnRef", "99999");
            unknown.put("vnp_SecureHash", sign(unknown));
            assertThat(ipn(unknown)).isEqualTo("01");

            Map<String, String> garbage = callback(p.payUrl(), "00", "1", null);
            garbage.put("vnp_TxnRef", "abc");
            garbage.put("vnp_SecureHash", sign(garbage));
            assertThat(ipn(garbage)).isEqualTo("99");
            assertThat(payStatus(p.orderId())).isEqualTo("UNPAID");
        }

        // ---------- thất bại và thử lại ----------

        @Test
        void khachHuyThanhToan_donVanConHan_thuLaiDuocVaTraTienThanhCong() {
            Pending p = pendingOrder(1);
            assertThat(ipn(callback(p.payUrl(), "24", "0", null))).isEqualTo("00"); // 24 = khách hủy giao dịch
            assertThat(jdbc.queryForObject("SELECT status FROM payments WHERE order_id = ?", String.class, p.orderId()))
                    .isEqualTo("FAILED");
            assertThat(payStatus(p.orderId())).isEqualTo("UNPAID");
            assertThat(orderStatus(p.orderId())).isEqualTo("PENDING");

            String url2 = post("/api/payments/" + p.orderId() + "/vnpay-url", p.buyer().token(), null, 200)
                    .get("paymentUrl").asText();
            assertThat(count("SELECT COUNT(*) FROM payments WHERE order_id = ?", p.orderId())).isEqualTo(2); // mỗi lần
                                                                                                             // thử
                                                                                                             // là một
                                                                                                             // giao
                                                                                                             // dịch
                                                                                                             // riêng

            assertThat(ipn(callback(url2, "00", "14000005", null))).isEqualTo("00");
            assertThat(payStatus(p.orderId())).isEqualTo("PAID");

            post("/api/payments/" + p.orderId() + "/vnpay-url", p.buyer().token(), null, 400); // đã trả rồi thì không
                                                                                               // tạo
                                                                                               // link nữa
        }

        // ---------- trả tiền sau khi đơn bị tự hủy ----------

        @Test
        void traTienSauKhiDonBiTuHuy_ghiNhanDaTraVaChoNhanVienHoanTien() {
            Pending p = pendingOrder(2);
            assertThat(stockOf(p.variantId())).isEqualTo(8);

            forceExpire(p.orderId());
            expirationJob.cancelExpiredOrders();
            assertThat(orderStatus(p.orderId())).isEqualTo("CANCELLED");
            assertThat(stockOf(p.variantId())).isEqualTo(10);

            assertThat(ipn(callback(p.payUrl(), "00", "14000006", null))).isEqualTo("00"); // tiền đã về nhưng đơn đã
                                                                                           // hủy

            assertThat(payStatus(p.orderId())).isEqualTo("PAID");
            assertThat(orderStatus(p.orderId())).isEqualTo("CANCELLED");
            assertThat(stockOf(p.variantId())).isEqualTo(10); // kho không bị trừ lại

            put("/api/staff/orders/" + p.orderId() + "/refunded", admin, null, 200);
            assertThat(payStatus(p.orderId())).isEqualTo("REFUNDED");
            put("/api/staff/orders/" + p.orderId() + "/refunded", admin, null, 400); // không đánh dấu hoàn tiền 2 lần
            assertLedgerConsistent();
        }

        @Test
        void thanhToanVaTuHuyXayRaCungLuc_ketQuaLuonNhatQuan() {
            for (int round = 0; round < 3; round++) { // lặp vài lần để dễ bắt lỗi thứ tự
                Pending p = pendingOrder(1);
                forceExpire(p.orderId());
                Map<String, String> cb = callback(p.payUrl(), "00", "1500000" + round, null);

                parallel(List.of(
                        () -> ipn(cb),
                        () -> {
                            expirationJob.cancelExpiredOrders();
                            return "job";
                        }));

                assertThat(payStatus(p.orderId())).isEqualTo("PAID"); // tiền đã nhận thì phải ghi nhận
                int expectedStock = orderStatus(p.orderId()).equals("CANCELLED") ? 10 : 9;
                assertThat(stockOf(p.variantId())).as("vòng %d", round).isEqualTo(expectedStock);
            }
            assertLedgerConsistent();
        }
    }

    // ======================= VnPayGatewayTest.java =======================
    @Nested
    class VnPayGatewayTest {

        private VnPayGateway gateway;

        @BeforeEach
        void setUp() {
            gateway = new VnPayGateway();
            ReflectionTestUtils.setField(gateway, "tmnCode", "TESTCODE");
            ReflectionTestUtils.setField(gateway, "hashSecret", "SECRET1234567890");
            ReflectionTestUtils.setField(gateway, "payUrl", "https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
            ReflectionTestUtils.setField(gateway, "returnUrl", "http://localhost:8080/api/payments/vnpay-return");
        }

        private String buildUrl() {
            return gateway.buildPaymentUrl(7L, new BigDecimal("450000"), "DH123", "127.0.0.1",
                    LocalDateTime.now().plusMinutes(30));
        }

        private Map<String, String> parse(String url) {
            Map<String, String> m = new HashMap<>();
            for (String pair : url.substring(url.indexOf('?') + 1).split("&")) {
                String[] kv = pair.split("=", 2);
                m.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                        URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
            return m;
        }

        @Test
        void duLieuNguyenVen_thiChuKyHopLe() {
            assertThat(gateway.verify(parse(buildUrl()))).isTrue();
        }

        @Test
        void suaSoTien_thiChuKySai() {
            Map<String, String> params = parse(buildUrl());
            params.put("vnp_Amount", "100");
            assertThat(gateway.verify(params)).isFalse();
        }

        @Test
        void thieuChuKy_thiTuChoi() {
            Map<String, String> params = parse(buildUrl());
            params.remove("vnp_SecureHash");
            assertThat(gateway.verify(params)).isFalse();
        }

        @Test
        void soTienDuocNhan100() {
            assertThat(parse(buildUrl()).get("vnp_Amount")).isEqualTo("45000000"); // 450.000đ x 100
        }
    }

    // ======================= CouponIT.java =======================
    @Nested
    class CouponIT {

        String admin;

        @BeforeEach
        void init() {
            admin = adminToken();
        }

        private JsonNode validate(String token, String code, long subtotal, int expected) {
            return post("/api/coupons/validate", token, Map.of("code", code, "subtotal", subtotal), expected);
        }

        @Test
        void phanTram_coTranGiamToiDa() {
            Map<String, Object> b = couponBody("GIAM10", "PERCENT", 10);
            b.put("maxDiscount", 100000);
            b.put("minOrderAmount", 300000);
            createCoupon(admin, b);
            String t = newCustomer().token();

            JsonNode big = validate(t, "GIAM10", 1_250_000, 200); // 10% = 125.000 nhưng trần 100.000
            assertThat(big.get("discountAmount").asLong()).isEqualTo(100_000);
            assertThat(big.get("finalAmount").asLong()).isEqualTo(1_150_000);
            assertThat(validate(t, "GIAM10", 500_000, 200).get("discountAmount").asLong()).isEqualTo(50_000);
        }

        @Test
        void codeKhongPhanBietHoaThuong_taoMaLuuInHoa() {
            createCoupon(admin, couponBody("giam10", "PERCENT", 10));
            assertThat(validate(newCustomer().token(), "GiAm10", 200_000, 200).get("code").asText())
                    .isEqualTo("GIAM10");
        }

        @Test
        void codeCoDinh_khongBaoGioGiamQuaTienHang() {
            createCoupon(admin, couponBody("BIG500K", "FIXED", 500_000));
            assertThat(validate(newCustomer().token(), "BIG500K", 200_000, 200).get("discountAmount").asLong())
                    .isEqualTo(200_000);
        }

        @Test
        void khongHopLe_400KemLyDo() {
            String t = newCustomer().token();

            Map<String, Object> minOrder = couponBody("MIN", "FIXED", 50_000);
            minOrder.put("minOrderAmount", 300_000);
            createCoupon(admin, minOrder);
            validate(t, "MIN", 299_999, 400);
            validate(t, "MIN", 300_000, 200); // đúng ngưỡng thì được

            Map<String, Object> expired = couponBody("HETHAN", "FIXED", 10_000);
            expired.put("startDate", LocalDateTime.now().minusDays(10).withNano(0).toString());
            expired.put("endDate", LocalDateTime.now().minusDays(1).withNano(0).toString());
            createCoupon(admin, expired);
            validate(t, "HETHAN", 500_000, 400);

            Map<String, Object> future = couponBody("CHUABATDAU", "FIXED", 10_000);
            future.put("startDate", LocalDateTime.now().plusDays(1).withNano(0).toString());
            future.put("endDate", LocalDateTime.now().plusDays(5).withNano(0).toString());
            createCoupon(admin, future);
            validate(t, "CHUABATDAU", 500_000, 400);

            Map<String, Object> off = couponBody("TAT", "FIXED", 10_000);
            off.put("active", false);
            createCoupon(admin, off);
            validate(t, "TAT", 500_000, 400);

            validate(t, "KHONGTONTAI", 500_000, 400);
        }

        @Test
        void adminTaoMaSai_400Hoac409Hoac403() {
            createCoupon(admin, couponBody("TRUNG", "FIXED", 10_000));
            post("/api/admin/coupons", admin, couponBody("TRUNG", "FIXED", 10_000), 409);

            post("/api/admin/coupons", admin, couponBody("QUA100", "PERCENT", 101), 400); // quá 100%

            Map<String, Object> dates = couponBody("NGAY", "FIXED", 1_000);
            dates.put("endDate", LocalDateTime.now().minusDays(5).withNano(0).toString()); // kết thúc trước khi bắt đầu
            post("/api/admin/coupons", admin, dates, 400);

            Map<String, Object> badCode = couponBody("MÃ CÓ DẤU", "FIXED", 1_000);
            post("/api/admin/coupons", admin, badCode, 400);

            post("/api/admin/coupons", newCustomer().token(), couponBody("HACK", "FIXED", 1), 403);
        }

        @Test
        void tatMaBangApi_khachKhongDungDuoc() {
            long id = createCoupon(admin, couponBody("BATTAT", "FIXED", 10_000));
            String t = newCustomer().token();
            validate(t, "BATTAT", 100_000, 200);
            put("/api/admin/coupons/" + id + "/active", admin, Map.of("active", false), 200);
            validate(t, "BATTAT", 100_000, 400);
        }

        @Test
        void giamGiaDuocDungKhiDatHang_giuongGioiHanMoiKhach_vaHuyDonTraLaiLuot() {
            createCoupon(admin, couponBody("MOT_LAN", "FIXED", 50_000)); // perUserLimit = 1
            Prod p = createProduct(admin, "Áo mã", 200_000, null, "M/Đen");
            stock(admin, p.variants().get(0), 10);
            Buyer b = newBuyer();

            addToCart(b.token(), p.variants().get(0), 1);
            JsonNode order = placeOrder(b, "COD", "MOT_LAN", 201);
            assertThat(order.get("discountAmount").asLong()).isEqualTo(50_000);
            assertThat(count("SELECT used_count FROM coupons WHERE code = 'MOT_LAN'")).isEqualTo(1);

            validate(b.token(), "MOT_LAN", 200_000, 400); // đã dùng hết lượt của người này
            addToCart(b.token(), p.variants().get(0), 1);
            placeOrder(b, "COD", "MOT_LAN", 400);
            assertThat(count("SELECT COUNT(*) FROM orders")).isEqualTo(1); // đơn thứ 2 không được tạo
            assertThat(stockOf(p.variants().get(0))).isEqualTo(9); // 10 - 1 (đơn đầu); món trong giỏ chưa bị trừ kho

            // Hủy đơn đầu: trả lại lượt dùng
            put("/api/orders/" + order.get("id").asLong() + "/cancel", b.token(), null, 204);
            assertThat(count("SELECT used_count FROM coupons WHERE code = 'MOT_LAN'")).isZero();
            assertThat(count("SELECT COUNT(*) FROM coupon_usages")).isZero();
            validate(b.token(), "MOT_LAN", 200_000, 200); // dùng lại được
        }

        @Test
        void tongSoLuotGioiHan_nguoiThuHaiKhongDungDuoc() {
            Map<String, Object> b = couponBody("CHIMOT", "FIXED", 10_000);
            b.put("usageLimit", 1);
            createCoupon(admin, b);
            Prod p = createProduct(admin, "Áo hạn lượt", 200_000, null, "M/Đen");
            stock(admin, p.variants().get(0), 10);

            Buyer first = newBuyer();
            addToCart(first.token(), p.variants().get(0), 1);
            placeOrder(first, "COD", "CHIMOT", 201);

            validate(newCustomer().token(), "CHIMOT", 200_000, 400); // hết lượt
        }
    }

    // ======================= ReportIT.java =======================
    @Nested
    class ReportIT {

        @Test
        void baoCao_chiTinhDonDaHoanTat_dungSoLieu() {
            String admin = adminToken();
            Prod p1 = createProduct(admin, "Áo bán chạy", 450_000, null, "M/Đen");
            Prod p2 = createProduct(admin, "Quần ít bán", 300_000, null, "M/Đen");
            stock(admin, p1.variants().get(0), 50);
            stock(admin, p2.variants().get(0), 50);

            Buyer b1 = newBuyer();
            Buyer b2 = newBuyer();
            Buyer b3 = newBuyer();
            Buyer b4 = newBuyer();
            Buyer b5 = newBuyer();

            addToCart(b1.token(), p1.variants().get(0), 1); // 450.000 + 30.000 = 480.000
            complete(admin, placeCod(b1).get("id").asLong());
            addToCart(b2.token(), p1.variants().get(0), 2); // 900.000 + 30.000 = 930.000
            complete(admin, placeCod(b2).get("id").asLong());
            addToCart(b3.token(), p2.variants().get(0), 1); // 300.000 + 30.000 = 330.000
            complete(admin, placeCod(b3).get("id").asLong());

            addToCart(b4.token(), p2.variants().get(0), 5); // đơn bị hủy: không được tính
            long cancelled = placeCod(b4).get("id").asLong();
            put("/api/orders/" + cancelled + "/cancel", b4.token(), null, 204);

            addToCart(b5.token(), p1.variants().get(0), 1); // đơn chưa xử lý: không được tính
            placeCod(b5);

            // ----- doanh thu -----
            JsonNode day = get("/api/admin/reports/revenue?groupBy=day", admin, 200);
            assertThat(day.get("totalOrders").asLong()).isEqualTo(3);
            assertThat(day.get("totalRevenue").asLong()).isEqualTo(1_740_000);
            assertThat(day.get("points")).hasSize(1);
            assertThat(day.at("/points/0/period").asText()).isEqualTo(LocalDate.now().toString());

            JsonNode month = get("/api/admin/reports/revenue?groupBy=month", admin, 200);
            assertThat(month.at("/points/0/period").asText()).isEqualTo(LocalDate.now().toString().substring(0, 7));
            assertThat(month.get("totalRevenue").asLong()).isEqualTo(1_740_000);

            // ----- đơn theo trạng thái -----
            Map<String, Long> byStatus = new HashMap<>();
            get("/api/admin/reports/order-status", admin, 200)
                    .forEach(n -> byStatus.put(n.get("status").asText(), n.get("total").asLong()));
            assertThat(byStatus).containsEntry("COMPLETED", 3L).containsEntry("CANCELLED", 1L).containsEntry("PENDING",
                    1L);

            // ----- sản phẩm bán chạy -----
            JsonNode top = get("/api/admin/reports/top-products?limit=5", admin, 200);
            assertThat(top.get(0).get("productName").asText()).isEqualTo("Áo bán chạy");
            assertThat(top.get(0).get("quantity").asLong()).isEqualTo(3); // 1 + 2, không tính đơn chưa xong
            assertThat(top.get(1).get("quantity").asLong()).isEqualTo(1); // không tính 5 cái của đơn đã hủy

            // ----- khách mua nhiều -----
            JsonNode customers = get("/api/admin/reports/top-customers?limit=5", admin, 200);
            assertThat(customers.get(0).get("email").asText()).isEqualTo(b2.email());
            assertThat(customers.get(0).get("spent").asLong()).isEqualTo(930_000);
            assertThat(customers).hasSize(3);
        }

        @Test
        void khoangNgaySai_400_vaChiAdminXemDuoc() {
            String admin = adminToken();
            LocalDate today = LocalDate.now();
            get("/api/admin/reports/revenue?from=" + today + "&to=" + today.minusDays(1), admin, 400);
            get("/api/admin/reports/revenue?from=" + today.minusDays(400) + "&to=" + today, admin, 400);
            get("/api/admin/reports/revenue?from=" + today.minusDays(5) + "&to=" + today, admin, 200);

            get("/api/admin/reports/revenue", newCustomer().token(), 403);
        }
    }

    // ======================= ReviewIT.java =======================
    @Nested
    class ReviewIT {

        String admin;
        Prod p;
        long v;

        @BeforeEach
        void init() {
            admin = adminToken();
            p = createProduct(admin, "Áo đánh giá", 100_000, null, "M/Đen");
            v = p.variants().get(0);
            stock(admin, v, 20);
        }

        /** Khách mua và đơn đã hoàn tất. Trả về id dòng hàng (orderItemId). */
        private long boughtAndCompleted(Buyer b) {
            addToCart(b.token(), v, 1);
            JsonNode o = placeCod(b);
            complete(admin, o.get("id").asLong());
            return o.at("/items/0/id").asLong();
        }

        private JsonNode product() {
            return get("/api/products/" + p.slug(), null, 200);
        }

        @Test
        void chiDanhGiaKhiDonDaHoanTat() {
            Buyer b = newBuyer();
            addToCart(b.token(), v, 1);
            JsonNode o = placeCod(b);
            long item = o.at("/items/0/id").asLong();

            post("/api/reviews", b.token(), Map.of("orderItemId", item, "rating", 5), 400); // đơn chưa hoàn tất
            complete(admin, o.get("id").asLong());
            post("/api/reviews", b.token(), Map.of("orderItemId", item, "rating", 5, "comment", "Tốt"), 201);
        }

        @Test
        void moiDongHangDanhGiaMotLan_khongDanhGiaHangCuaNguoiKhac() {
            Buyer b = newBuyer();
            long item = boughtAndCompleted(b);

            post("/api/reviews", newBuyer().token(), Map.of("orderItemId", item, "rating", 1), 404);
            post("/api/reviews", b.token(), Map.of("orderItemId", item, "rating", 4), 201);
            post("/api/reviews", b.token(), Map.of("orderItemId", item, "rating", 5), 409);
            post("/api/reviews", null, Map.of("orderItemId", item, "rating", 5), 401);
        }

        @Test
        void diemSaiHoacThieuDuLieu_400() {
            Buyer b = newBuyer();
            long item = boughtAndCompleted(b);
            post("/api/reviews", b.token(), Map.of("orderItemId", item, "rating", 0), 400);
            post("/api/reviews", b.token(), Map.of("orderItemId", item, "rating", 6), 400);
            post("/api/reviews", b.token(), Map.of("rating", 5), 400);
        }

        @Test
        void diemTrungBinhDuocTinhLai_khiThemVaKhiNhanVienGoDanhGia() {
            Buyer b1 = newBuyer();
            Buyer b2 = newBuyer();
            long i1 = boughtAndCompleted(b1);
            long i2 = boughtAndCompleted(b2);

            post("/api/reviews", b1.token(), Map.of("orderItemId", i1, "rating", 5, "comment", "Rất tốt"), 201);
            assertThat(product().get("ratingAvg").asDouble()).isEqualTo(5.0);
            assertThat(product().get("reviewCount").asInt()).isEqualTo(1);

            long r2 = post("/api/reviews", b2.token(), Map.of("orderItemId", i2, "rating", 2), 201).get("id").asLong();
            assertThat(product().get("ratingAvg").asDouble()).isEqualTo(3.5);
            assertThat(product().get("reviewCount").asInt()).isEqualTo(2);

            JsonNode list = get("/api/products/" + p.id() + "/reviews", null, 200); // công khai
            assertThat(list.get("totalElements").asInt()).isEqualTo(2);
            assertThat(list.at("/content/0/userName").asText()).isNotBlank();

            delete("/api/staff/reviews/" + r2, admin, 204);
            assertThat(product().get("ratingAvg").asDouble()).isEqualTo(5.0);
            assertThat(product().get("reviewCount").asInt()).isEqualTo(1);
            delete("/api/staff/reviews/" + r2, admin, 404);
            delete("/api/staff/reviews/" + r2, b1.token(), 403);
        }

        // ---------------- Yêu thích ----------------

        @Test
        void yeuThich_themHaiLanKhongTrung_xoa_sanPhamAnThiBienMat_khongYeuThichDuocHangKhongTonTai() {
            String t = newCustomer().token();

            post("/api/wishlist/" + p.id(), t, null, 204);
            post("/api/wishlist/" + p.id(), t, null, 204); // lần 2 vẫn ổn
            assertThat(get("/api/wishlist", t, 200).get("content")).hasSize(1);
            assertThat(count("SELECT COUNT(*) FROM wishlists")).isEqualTo(1);

            put("/api/staff/products/" + p.id() + "/active", admin, Map.of("active", false), 200);
            assertThat(get("/api/wishlist", t, 200).get("content")).isEmpty(); // sản phẩm đã ẩn
            put("/api/staff/products/" + p.id() + "/active", admin, Map.of("active", true), 200);

            delete("/api/wishlist/" + p.id(), t, 204);
            assertThat(get("/api/wishlist", t, 200).get("content")).isEmpty();

            post("/api/wishlist/999999", t, null, 404);
            get("/api/wishlist", null, 401);
        }
    }

    // ======================= AddressIT.java =======================
    @Nested
    class AddressIT {

        private Map<String, Object> addr(String street, boolean makeDefault) {
            return Map.of("receiverName", "Người nhận", "phone", "0901234567", "province", "Hà Nội",
                    "district", "Cầu Giấy", "ward", "Dịch Vọng", "street", street, "defaultAddress", makeDefault);
        }

        private long defaults(long userId) {
            return count("SELECT COUNT(*) FROM addresses WHERE user_id = ? AND is_default", userId);
        }

        @Test
        void diaChiDauTienLuonLaMacDinh_diaChiMoiDatMacDinhThiChuyenDoi() {
            Session u = newCustomer();
            long a1 = post("/api/users/me/addresses", u.token(), addr("Số 1", false), 201).get("id").asLong();
            long a2 = post("/api/users/me/addresses", u.token(), addr("Số 2", false), 201).get("id").asLong();
            long a3 = post("/api/users/me/addresses", u.token(), addr("Số 3", true), 201).get("id").asLong();

            assertThat(defaults(u.id())).isEqualTo(1);
            JsonNode list = get("/api/users/me/addresses", u.token(), 200);
            assertThat(list.get(0).get("id").asLong()).isEqualTo(a3); // mặc định đứng đầu
            assertThat(list.get(0).get("defaultAddress").asBoolean()).isTrue();

            put("/api/users/me/addresses/" + a1 + "/default", u.token(), null, 204);
            assertThat(defaults(u.id())).isEqualTo(1);
            assertThat(get("/api/users/me/addresses", u.token(), 200).get(0).get("id").asLong()).isEqualTo(a1);
        }

        @Test
        void xoaDiaChiMacDinh_diaChiConLaiLenThayThe() {
            Session u = newCustomer();
            post("/api/users/me/addresses", u.token(), addr("Số 1", false), 201);
            long a2 = post("/api/users/me/addresses", u.token(), addr("Số 2", true), 201).get("id").asLong();

            delete("/api/users/me/addresses/" + a2, u.token(), 204);

            assertThat(defaults(u.id())).isEqualTo(1);
        }

        @Test
        void khongDungDuocDiaChiCuaNguoiKhac_404() {
            Session a = newCustomer();
            Session b = newCustomer();
            long addrOfA = post("/api/users/me/addresses", a.token(), addr("Nhà A", false), 201).get("id").asLong();

            put("/api/users/me/addresses/" + addrOfA, b.token(), addr("Đã bị sửa", false), 404);
            put("/api/users/me/addresses/" + addrOfA + "/default", b.token(), null, 404);
            delete("/api/users/me/addresses/" + addrOfA, b.token(), 404);
            assertThat(get("/api/users/me/addresses", a.token(), 200)).hasSize(1);
        }

        @Test
        void duLieuSai_400() {
            String token = newCustomer().token();
            post("/api/users/me/addresses", token,
                    Map.of("receiverName", "A", "phone", "abc", "province", "HN", "district", "CG",
                            "ward", "DV", "street", "", "defaultAddress", false),
                    400);
        }
    }

    // ======================= AuthIT.java =======================
    @Nested
    class AuthIT {

        private Map<String, String> reg(String email) {
            return Map.of("email", email, "password", "12345678", "fullName", "Trần Văn An", "phone", "0901234567");
        }

        // ---------------- Đăng ký ----------------

        @Test
        void dangKy_thanhCong_matKhauDuocMaHoaVaKhongLoRaNgoai() {
            JsonNode r = post("/api/auth/register", null, reg("an@test.local"), 201);

            assertThat(r.get("token").asText()).isNotBlank();
            assertThat(r.at("/user/role").asText()).isEqualTo("CUSTOMER");
            assertThat(r.get("user").has("password")).isFalse();

            String stored = jdbc.queryForObject("SELECT password FROM users WHERE email = 'an@test.local'",
                    String.class);
            assertThat(stored).startsWith("$2a$").isNotEqualTo("12345678");
        }

        @Test
        void dangKy_trungEmailKhongPhanBietHoaThuong_409() {
            post("/api/auth/register", null, reg("an@test.local"), 201);
            post("/api/auth/register", null, reg("AN@Test.Local"), 409);
        }

        @Test
        void dangKy_duLieuSai_400KemLoiTungTruong() {
            JsonNode r = post("/api/auth/register", null,
                    Map.of("email", "khong-phai-email", "password", "123", "fullName", "", "phone", "123"), 400);
            for (String field : new String[] { "email", "password", "fullName", "phone" }) {
                assertThat(r.at("/errors/" + field).asText()).as("lỗi của " + field).isNotBlank();
            }
        }

        // ---------------- Đăng nhập, khóa tài khoản ----------------

        @Test
        void dangNhap_saiMatKhauHoacSaiEmail_401CungMotThongBao() {
            Session u = newCustomer();
            JsonNode saiMk = post("/api/auth/login", null, Map.of("email", u.email(), "password", "sai-mat-khau"), 401);
            JsonNode saiEmail = post("/api/auth/login", null,
                    Map.of("email", "khong-ton-tai@test.local", "password", "12345678"), 401);
            assertThat(saiMk.get("message").asText()).isEqualTo(saiEmail.get("message").asText()); // không lộ email nào
                                                                                                   // tồn
                                                                                                   // tại
        }

        @Test
        void khoaTaiKhoan_matQuyenNgayLapTuc_moKhoaThiDungLai() {
            Session u = newCustomer();
            String admin = adminToken();

            put("/api/admin/users/" + u.id() + "/status", admin, Map.of("enabled", false), 200);
            post("/api/auth/login", null, Map.of("email", u.email(), "password", "12345678"), 403);
            get("/api/users/me", u.token(), 401); // token cũ bị chặn ngay, không chờ hết hạn

            put("/api/admin/users/" + u.id() + "/status", admin, Map.of("enabled", true), 200);
            get("/api/users/me", u.token(), 200);
        }

        @Test
        void adminKhongTuKhoaChinhMinh_400() {
            put("/api/admin/users/" + userId(ADMIN_EMAIL) + "/status", adminToken(), Map.of("enabled", false), 400);
        }

        @Test
        void tokenRac_401() {
            get("/api/users/me", "abc", 401);
            get("/api/users/me", "abc.def.ghi", 401);
        }

        // ---------------- Phân quyền ----------------

        @Test
        void khongCoToken_cacApiCanDangNhapTra401() {
            String[][] apis = {
                    { "GET", "/api/users/me" }, { "GET", "/api/users/me/addresses" }, { "GET", "/api/cart" },
                    { "POST", "/api/orders" }, { "GET", "/api/orders" }, { "GET", "/api/wishlist" },
                    { "POST", "/api/reviews" }, { "POST", "/api/coupons/validate" },
                    { "GET", "/api/staff/orders" }, { "GET", "/api/admin/users" } };
            for (String[] a : apis) {
                assertThat(status(call(org.springframework.http.HttpMethod.valueOf(a[0]), a[1], null,
                        a[0].equals("POST") ? Map.of() : null))).as(a[0] + " " + a[1]).isEqualTo(401);
            }
        }

        @Test
        void apiCongKhai_khongCanToken() {
            for (String url : new String[] { "/api/products", "/api/categories", "/api/brands", "/api/shop-info" }) {
                get(url, null, 200);
            }
        }

        @Test
        void khachGoiApiNhanVienVaAdmin_403() {
            String token = newCustomer().token();
            String[] urls = { "/api/staff/orders", "/api/staff/products", "/api/staff/inventory/low-stock",
                    "/api/admin/users", "/api/admin/coupons", "/api/admin/reports/revenue" };
            for (String url : urls)
                get(url, token, 403);
            post("/api/staff/inventory/import", token, Map.of("variantId", 1, "quantity", 1), 403);
        }

        @Test
        void capQuyenNhanVien_nhanVienVaoDuocApiStaffNhungKhongVaoDuocApiAdmin() {
            Session u = newCustomer();
            String admin = adminToken();

            put("/api/admin/users/" + u.id() + "/role", admin, Map.of("role", "STAFF"), 200);

            get("/api/staff/inventory/low-stock", u.token(), 200); // cùng token cũ, quyền mới có hiệu lực ngay
            get("/api/admin/users", u.token(), 403);
            get("/api/admin/reports/order-status", u.token(), 200);
            get("/api/admin/reports/top-customers", u.token(), 403);
            get("/api/admin/reports/top-products", u.token(), 403);
            get("/api/admin/reports/revenue", u.token(), 403);
        }

        @Test
        void doiVaiTro_khongCapAdmin_khongTuDoiMinh() {
            Session u = newCustomer();
            String admin = adminToken();
            put("/api/admin/users/" + u.id() + "/role", admin, Map.of("role", "ADMIN"), 400);
            put("/api/admin/users/" + userId(ADMIN_EMAIL) + "/role", admin, Map.of("role", "STAFF"), 400);
        }

        // ---------------- Hồ sơ, đổi mật khẩu ----------------

        @Test
        void capNhatHoSo_thanhCongVaSaiSoDienThoai() {
            String token = newCustomer().token();
            JsonNode r = put("/api/users/me", token, Map.of("fullName", "Tên Mới", "phone", "0912345678"), 200);
            assertThat(r.get("fullName").asText()).isEqualTo("Tên Mới");
            put("/api/users/me", token, Map.of("fullName", "Tên Mới", "phone", "12"), 400);
        }

        @Test
        void doiMatKhau_saiMatKhauCu400_dungThi204VaDangNhapDuocBangMatKhauMoi() {
            Session u = newCustomer();
            put("/api/users/me/password", u.token(), Map.of("oldPassword", "sai", "newPassword", "matkhaumoi1"), 400);
            put("/api/users/me/password", u.token(), Map.of("oldPassword", "12345678", "newPassword", "matkhaumoi1"),
                    204);

            post("/api/auth/login", null, Map.of("email", u.email(), "password", "matkhaumoi1"), 200);
            post("/api/auth/login", null, Map.of("email", u.email(), "password", "12345678"), 401);
        }

        // ---------------- Quên mật khẩu bằng OTP ----------------

        private String capturedOtp(String email) {
            ArgumentCaptor<String> otp = ArgumentCaptor.forClass(String.class);
            verify(mailService).sendOtp(eq(email), otp.capture());
            return otp.getValue();
        }

        @Test
        void quenMatKhau_otpDung_doiDuocMatKhau_vaChiDungMotLan() {
            Session u = newCustomer();
            post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            String otp = capturedOtp(u.email());
            assertThat(otp).matches("\\d{6}");

            post("/api/auth/reset-password", null,
                    Map.of("email", u.email(), "otp", otp, "newPassword", "matkhaumoi123"),
                    200);
            post("/api/auth/login", null, Map.of("email", u.email(), "password", "matkhaumoi123"), 200);
            post("/api/auth/login", null, Map.of("email", u.email(), "password", "12345678"), 401);

            // dùng lại mã cũ
            post("/api/auth/reset-password", null, Map.of("email", u.email(), "otp", otp, "newPassword", "khac12345"),
                    400);
        }

        @Test
        void quenMatKhau_otpDuocLuuDangMaHoa() {
            Session u = newCustomer();
            post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            String otp = capturedOtp(u.email());
            String stored = jdbc.queryForObject("SELECT otp_hash FROM password_reset_otps WHERE email = ?",
                    String.class,
                    u.email());
            assertThat(stored).isNotEqualTo(otp).startsWith("$2a$");
        }

        @Test
        void quenMatKhau_nhapSai5Lan_maBiHuyDuNhapDungLanSau() {
            Session u = newCustomer();
            post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            String otp = capturedOtp(u.email());
            String wrong = otp.equals("111111") ? "222222" : "111111";

            for (int i = 0; i < 5; i++) {
                post("/api/auth/reset-password", null,
                        Map.of("email", u.email(), "otp", wrong, "newPassword", "matkhaumoi123"), 400);
            }
            // Số lần sai phải được LƯU dù request trả lỗi (noRollbackFor), nếu không kẻ xấu
            // thử vô hạn lần
            assertThat(count("SELECT attempts FROM password_reset_otps WHERE email = ?", u.email())).isEqualTo(5);

            post("/api/auth/reset-password", null,
                    Map.of("email", u.email(), "otp", otp, "newPassword", "matkhaumoi123"),
                    400);
            post("/api/auth/login", null, Map.of("email", u.email(), "password", "matkhaumoi123"), 401);
        }

        @Test
        void quenMatKhau_otpHetHan_400() {
            Session u = newCustomer();
            post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            String otp = capturedOtp(u.email());
            jdbc.update("UPDATE password_reset_otps SET expires_at = ? WHERE email = ?",
                    Timestamp.valueOf(LocalDateTime.now().minusMinutes(1)), u.email());

            post("/api/auth/reset-password", null,
                    Map.of("email", u.email(), "otp", otp, "newPassword", "matkhaumoi123"),
                    400);
        }

        @Test
        void quenMatKhau_xinLaiTrong60Giay_chiGuiMotMail() {
            Session u = newCustomer();
            post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            verify(mailService, times(1)).sendOtp(eq(u.email()), any());
        }

        @Test
        void quenMatKhau_emailKhongTonTai_cungCauTraLoiVaKhongGuiMail() {
            Session u = newCustomer();
            JsonNode co = post("/api/auth/forgot-password", null, Map.of("email", u.email()), 200);
            JsonNode khong = post("/api/auth/forgot-password", null, Map.of("email", "khong-co@test.local"), 200);

            assertThat(khong.get("message").asText()).isEqualTo(co.get("message").asText());
            verify(mailService, never()).sendOtp(eq("khong-co@test.local"), any());
        }

        // ---------------- Google (chỉ kiểm tra phần từ chối; đăng nhập thật làm thủ
        // công) ----------------

        @Test
        void dangNhapGoogle_tokenRac_401_thieuToken_400() {
            post("/api/auth/google", null, Map.of("idToken", "abc"), 401);
            post("/api/auth/google", null, Map.of("idToken", "a.b.c"), 401);
            post("/api/auth/google", null, Map.of("idToken", ""), 400);
        }
    }

    // ======================= CatalogIT.java =======================
    /**
     * Test nghiệp vụ module Catalog: danh mục, thương hiệu, sản phẩm, biến thể, ảnh
     * và tìm kiếm/lọc sản phẩm.
     */
    @Nested
    class CatalogIT {

        String admin;

        @BeforeEach
        void init() {
            admin = adminToken();
        }

        // ======================= Hàm hỗ trợ =======================

        private long brand(String name) {
            return post("/api/staff/brands", admin, Map.of("name", name), 201).get("id").asLong();
        }

        private Map<String, String> variant(String sku, String size, String color) {
            return Map.of("sku", sku, "size", size, "color", color);
        }

        /** Body tạo sản phẩm; test sửa các trường cần khác đi trước khi gửi. */
        private Map<String, Object> productBody(String name, long price, Long categoryId, Long brandId,
                List<Map<String, String>> variants) {
            Map<String, Object> b = new HashMap<>();
            b.put("name", name);
            b.put("description", "Mô tả " + name);
            b.put("categoryId", categoryId);
            b.put("brandId", brandId);
            b.put("gender", "MEN");
            b.put("sportType", "Chạy bộ");
            b.put("price", price);
            b.put("variants", variants);
            return b;
        }

        private JsonNode createProduct(String name, long price, Long categoryId, Long brandId, String gender,
                String sportType, String... variantSpecs) {
            List<Map<String, String>> vs = new ArrayList<>();
            int i = 0;
            for (String spec : variantSpecs) {
                String[] sc = spec.split("/");
                vs.add(variant("SKU-" + System.nanoTime() + "-" + i++, sc[0], sc[1]));
            }
            Map<String, Object> b = productBody(name, price, categoryId, brandId, vs);
            b.put("gender", gender);
            b.put("sportType", sportType);
            return post("/api/staff/products", admin, b, 201);
        }

        private JsonNode node(JsonNode array, String name) {
            for (JsonNode n : array)
                if (name.equals(n.get("name").asText()))
                    return n;
            return null;
        }

        private List<String> names(JsonNode page) {
            List<String> r = new ArrayList<>();
            page.get("content").forEach(p -> r.add(p.get("name").asText()));
            return r;
        }

        private static String enc(String s) {
            return s; // MockMvc tự mã hóa URL; mã hóa trước sẽ bị mã hóa 2 lần
        }

        private long productCount() {
            return count("SELECT COUNT(*) FROM products");
        }

        /** Ảnh PNG giả nhưng có đủ chữ ký (magic bytes) nên qua được kiểm tra. */
        private static byte[] png() {
            byte[] b = new byte[32];
            byte[] sig = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };
            System.arraycopy(sig, 0, b, 0, sig.length);
            return b;
        }

        private MvcResult upload(long productId, String token, String contentType, byte[] content, Boolean main) {
            try {
                var rb = multipart("/api/staff/products/" + productId + "/images")
                        .file(new MockMultipartFile("file", "anh.png", contentType, content));
                if (main != null)
                    rb.param("main", String.valueOf(main));
                if (token != null)
                    rb.header("Authorization", "Bearer " + token);
                return mvc.perform(rb).andReturn();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        private JsonNode uploadOk(long productId, Boolean main) {
            return expect(201, upload(productId, admin, "image/png", png(), main));
        }

        private JsonNode staffDetail(long productId) {
            return get("/api/staff/products/" + productId, admin, 200);
        }

        private Path fileOf(String url) {
            return Path.of("target/test-uploads").toAbsolutePath().resolve(url.substring("/uploads/".length()));
        }

        // ======================= Danh mục =======================

        @Test
        void taoDanhMuc_slugBoDauVaTuTangSoKhiTrung() {
            JsonNode a = post("/api/staff/categories", admin, Map.of("name", "  Áo thun  "), 201);
            assertThat(a.get("name").asText()).isEqualTo("Áo thun"); // cắt khoảng trắng
            assertThat(a.get("slug").asText()).isEqualTo("ao-thun");
            assertThat(a.path("parentId").isNull()).isTrue();

            assertThat(post("/api/staff/categories", admin, Map.of("name", "Áo thun"), 201).get("slug").asText())
                    .isEqualTo("ao-thun-2");
            assertThat(post("/api/staff/categories", admin, Map.of("name", "ÁO THUN"), 201).get("slug").asText())
                    .isEqualTo("ao-thun-3");
        }

        @Test
        void taoDanhMuc_duLieuSai() {
            post("/api/staff/categories", admin, Map.of("name", ""), 400);
            post("/api/staff/categories", admin, Map.of("name", "   "), 400);
            post("/api/staff/categories", admin, Map.of("name", "x".repeat(101)), 400);
            post("/api/staff/categories", admin, Map.of("name", "Con", "parentId", 999_999), 404); // cha không có
            assertThat(count("SELECT COUNT(*) FROM categories")).isZero();
        }

        @Test
        void cayDanhMuc_congKhaiKhongCanDangNhap_choConNamDuoiCha() {
            long ao = category(admin, "Áo", null);
            category(admin, "Áo thun", ao);
            category(admin, "Áo khoác", ao);
            long quan = category(admin, "Quần", null);
            category(admin, "Quần short", quan);

            JsonNode tree = get("/api/categories", null, 200);
            assertThat(tree).hasSize(2); // chỉ 2 danh mục gốc
            JsonNode nodeAo = node(tree, "Áo");
            assertThat(nodeAo.get("slug").asText()).isEqualTo("ao");
            assertThat(nodeAo.get("children")).hasSize(2);
            assertThat(node(nodeAo.get("children"), "Áo thun")).isNotNull();
            assertThat(node(nodeAo.get("children"), "Áo khoác").get("children")).isEmpty();
            assertThat(node(tree, "Quần").get("children")).hasSize(1);
        }

        @Test
        void cayDanhMuc_nhieuCap() {
            long a = category(admin, "Cấp 1", null);
            long b = category(admin, "Cấp 2", a);
            category(admin, "Cấp 3", b);

            JsonNode l1 = get("/api/categories", null, 200).get(0);
            JsonNode l2 = l1.get("children").get(0);
            assertThat(l2.get("name").asText()).isEqualTo("Cấp 2");
            assertThat(l2.get("children").get(0).get("name").asText()).isEqualTo("Cấp 3");
        }

        @Test
        void suaDanhMuc_doiTenKhongDoiSlug_vaDoiDuocCha() {
            long ao = category(admin, "Áo", null);
            long quan = category(admin, "Quần", null);
            long thun = category(admin, "Áo thun", ao);

            JsonNode r = put("/api/staff/categories/" + thun, admin, Map.of("name", "Áo phông", "parentId", quan), 200);
            assertThat(r.get("name").asText()).isEqualTo("Áo phông");
            assertThat(r.get("slug").asText()).isEqualTo("ao-thun"); // đường dẫn cũ không đổi
            assertThat(r.get("parentId").asLong()).isEqualTo(quan);

            Map<String, Object> toRoot = new HashMap<>();
            toRoot.put("name", "Áo phông");
            toRoot.put("parentId", null);
            assertThat(put("/api/staff/categories/" + thun, admin, toRoot, 200).path("parentId").isNull()).isTrue();

            put("/api/staff/categories/999999", admin, Map.of("name", "X"), 404);
            put("/api/staff/categories/" + thun, admin, Map.of("name", "X", "parentId", 999_999), 404);
        }

        @Test
        void suaDanhMuc_khongChoLamChaCuaChinhMinhHoacConChau_tranVongLap() {
            long a = category(admin, "A", null);
            long b = category(admin, "B", a);
            long c = category(admin, "C", b);

            put("/api/staff/categories/" + a, admin, Map.of("name", "A", "parentId", a), 400); // cha là chính nó
            put("/api/staff/categories/" + a, admin, Map.of("name", "A", "parentId", b), 400); // cha là con
            put("/api/staff/categories/" + a, admin, Map.of("name", "A", "parentId", c), 400); // cha là cháu
            put("/api/staff/categories/" + b, admin, Map.of("name", "B", "parentId", c), 400);
            put("/api/staff/categories/" + c, admin, Map.of("name", "C", "parentId", a), 200); // chuyển lên cao là hợp
                                                                                               // lệ
        }

        @Test
        void xoaDanhMuc_chiXoaKhiKhongConConVaKhongConSanPham() {
            long cha = category(admin, "Cha", null);
            long con = category(admin, "Con", cha);
            long coHang = category(admin, "Có hàng", null);
            createProduct("Áo A", 100_000, coHang, null, "MEN", "Gym", "M/Đen");

            delete("/api/staff/categories/" + cha, admin, 400); // còn danh mục con
            delete("/api/staff/categories/" + coHang, admin, 400); // còn sản phẩm
            delete("/api/staff/categories/" + con, admin, 204);
            delete("/api/staff/categories/" + cha, admin, 204); // hết con thì xóa được
            delete("/api/staff/categories/" + cha, admin, 404);
            assertThat(count("SELECT COUNT(*) FROM categories")).isEqualTo(1);
        }

        // ======================= Thương hiệu =======================

        @Test
        void taoThuongHieu_trungTenKhongPhanBietHoaThuong_409() {
            JsonNode b = post("/api/staff/brands", admin,
                    Map.of("name", " Nike ", "logoUrl", "https://cdn.test/nike.png"), 201);
            assertThat(b.get("name").asText()).isEqualTo("Nike");
            assertThat(b.get("logoUrl").asText()).isEqualTo("https://cdn.test/nike.png");

            post("/api/staff/brands", admin, Map.of("name", "NIKE"), 409);
            post("/api/staff/brands", admin, Map.of("name", "nike "), 409);
            assertThat(count("SELECT COUNT(*) FROM brands")).isEqualTo(1);
        }

        @Test
        void taoThuongHieu_duLieuSai() {
            post("/api/staff/brands", admin, Map.of("name", ""), 400);
            post("/api/staff/brands", admin, Map.of("name", "x".repeat(101)), 400);
            post("/api/staff/brands", admin, Map.of("name", "Nike", "logoUrl", "x".repeat(256)), 400);
        }

        @Test
        void danhSachThuongHieu_congKhai() {
            brand("Nike");
            brand("Adidas");
            JsonNode list = get("/api/brands", null, 200);
            assertThat(list).hasSize(2);
            assertThat(list.get(0).get("name").asText()).isEqualTo("Adidas"); // xếp theo tên
            assertThat(list.get(1).get("name").asText()).isEqualTo("Nike");
        }

        @Test
        void suaThuongHieu_giuNguyenTenCuDuoc_trungTenThuongHieuKhac409() {
            long nike = brand("Nike");
            brand("Adidas");

            put("/api/staff/brands/" + nike, admin, Map.of("name", "Nike", "logoUrl", "https://x/logo.png"), 200);
            assertThat(
                    put("/api/staff/brands/" + nike, admin, Map.of("name", "Nike Việt Nam"), 200).get("name").asText())
                    .isEqualTo("Nike Việt Nam");
            put("/api/staff/brands/" + nike, admin, Map.of("name", "adidas"), 409);
            put("/api/staff/brands/999999", admin, Map.of("name", "Puma"), 404);
        }

        @Test
        void xoaThuongHieu_conSanPhamThiKhongXoaDuoc() {
            long nike = brand("Nike");
            long puma = brand("Puma");
            long cat = category(admin, "Áo", null);
            createProduct("Áo Nike", 100_000, cat, nike, "MEN", "Gym", "M/Đen");

            delete("/api/staff/brands/" + nike, admin, 400);
            delete("/api/staff/brands/" + puma, admin, 204);
            delete("/api/staff/brands/" + puma, admin, 404);
        }

        // ======================= Tạo / sửa sản phẩm =======================

        @Test
        void taoSanPham_thanhCong_chuanHoaSkuVaSize_tonKhoBanDauBang0() {
            long cat = category(admin, "Áo thun", null);
            long nike = brand("Nike");

            JsonNode p = post("/api/staff/products", admin, productBody("  Áo thun Nike Dri-FIT ", 450_000, cat, nike,
                    List.of(variant("  nk-001-m-den ", " m ", " Đen "), variant("nk-001-l-den", "l", "Đen"))), 201);

            assertThat(p.get("name").asText()).isEqualTo("Áo thun Nike Dri-FIT");
            assertThat(p.get("slug").asText()).isEqualTo("ao-thun-nike-dri-fit");
            assertThat(p.get("price").asLong()).isEqualTo(450_000);
            assertThat(p.get("active").asBoolean()).isTrue(); // mới tạo là đang bán
            assertThat(p.get("categoryName").asText()).isEqualTo("Áo thun");
            assertThat(p.get("brandName").asText()).isEqualTo("Nike");
            assertThat(p.get("gender").asText()).isEqualTo("MEN");
            assertThat(p.get("reviewCount").asInt()).isZero();
            assertThat(p.get("images")).isEmpty();

            JsonNode vs = p.get("variants");
            assertThat(vs).hasSize(2);
            assertThat(vs.get(0).get("sku").asText()).isEqualTo("NK-001-M-DEN"); // SKU viết hoa, cắt khoảng trắng
            assertThat(vs.get(0).get("size").asText()).isEqualTo("M");
            assertThat(vs.get(0).get("color").asText()).isEqualTo("Đen");
            assertThat(vs.get(0).get("stockQuantity").asInt()).isZero(); // tồn kho chỉ đổi qua module inventory
            assertThat(vs.get(0).get("active").asBoolean()).isTrue();
        }

        @Test
        void taoSanPham_khongCoBrandVaSportType_vanDuoc() {
            long cat = category(admin, "Giày", null);
            Map<String, Object> b = productBody("Giày chạy", 1_200_000, cat, null, List.of(variant("G1", "42", "Đen")));
            b.put("sportType", "   ");
            JsonNode p = post("/api/staff/products", admin, b, 201);
            assertThat(p.path("brandId").isNull()).isTrue();
            assertThat(p.path("brandName").isNull()).isTrue();
            assertThat(p.path("sportType").isNull()).isTrue(); // chuỗi trắng được lưu thành null
        }

        @Test
        void taoSanPham_giaBang0DuocPhep() {
            long cat = category(admin, "Quà tặng", null);
            post("/api/staff/products", admin, productBody("Túi quà", 0, cat, null, List.of(variant("Q1", "F", "Đỏ"))),
                    201);
        }

        @Test
        void taoSanPham_duLieuSai_400VaKhongTaoGi() {
            long cat = category(admin, "Áo", null);
            List<Map<String, String>> ok = List.of(variant("S1", "M", "Đen"));

            post("/api/staff/products", admin, productBody("Áo", 100_000, cat, null, null), 400); // không có biến thể
            post("/api/staff/products", admin, productBody("Áo", 100_000, cat, null, List.of()), 400);
            post("/api/staff/products", admin, productBody("", 100_000, cat, null, ok), 400); // thiếu tên
            post("/api/staff/products", admin, productBody("Áo", -1, cat, null, ok), 400); // giá âm
            post("/api/staff/products", admin, productBody("Áo", 100_000, null, null, ok), 400); // thiếu danh mục
            post("/api/staff/products", admin, productBody("x".repeat(201), 100_000, cat, null, ok), 400);

            Map<String, Object> noPrice = productBody("Áo", 100_000, cat, null, ok);
            noPrice.remove("price");
            post("/api/staff/products", admin, noPrice, 400);

            Map<String, Object> decimal = productBody("Áo", 100_000, cat, null, ok);
            decimal.put("price", 100_000.5); // VNĐ phải là số nguyên
            post("/api/staff/products", admin, decimal, 400);

            Map<String, Object> badGender = productBody("Áo", 100_000, cat, null, ok);
            badGender.put("gender", "ROBOT");
            post("/api/staff/products", admin, badGender, 400);

            Map<String, Object> noGender = productBody("Áo", 100_000, cat, null, ok);
            noGender.remove("gender");
            post("/api/staff/products", admin, noGender, 400);

            post("/api/staff/products", admin, productBody("Áo", 100_000, cat, null,
                    List.of(variant("", "M", "Đen"))), 400); // biến thể thiếu SKU
            post("/api/staff/products", admin, productBody("Áo", 100_000, cat, null,
                    List.of(variant("S1", "M", " "))), 400); // biến thể thiếu màu

            assertThat(productCount()).isZero();
        }

        @Test
        void taoSanPham_gioiTinhDungCaBonGiaTri() {
            long cat = category(admin, "Áo", null);
            int i = 0;
            for (String g : List.of("MEN", "WOMEN", "UNISEX", "KIDS")) {
                Map<String, Object> b = productBody("Áo " + g, 100_000, cat, null,
                        List.of(variant("G" + i++, "M", "Đen")));
                b.put("gender", g);
                post("/api/staff/products", admin, b, 201);
            }
        }

        @Test
        void taoSanPham_danhMucHoacThuongHieuKhongTonTai_404() {
            long cat = category(admin, "Áo", null);
            List<Map<String, String>> ok = List.of(variant("S1", "M", "Đen"));
            post("/api/staff/products", admin, productBody("Áo", 100_000, 999_999L, null, ok), 404);
            post("/api/staff/products", admin, productBody("Áo", 100_000, cat, 999_999L, ok), 404);
            assertThat(productCount()).isZero();
        }

        @Test
        void taoSanPham_trungSkuHoacTrungSizeMau_409VaHoanTacToanBo() {
            long cat = category(admin, "Áo", null);

            // trùng SKU ngay trong request (không phân biệt hoa thường)
            post("/api/staff/products", admin, productBody("Áo 1", 100_000, cat, null,
                    List.of(variant("DUP", "M", "Đen"), variant("dup", "L", "Đen"))), 409);
            // trùng cặp size + màu trong request (size so sánh sau khi viết hoa)
            post("/api/staff/products", admin, productBody("Áo 2", 100_000, cat, null,
                    List.of(variant("A1", "M", "Đen"), variant("A2", "m", "Đen"))), 409);

            assertThat(productCount()).as("sản phẩm bị rollback, không còn bản ghi dở dang").isZero();
            assertThat(count("SELECT COUNT(*) FROM product_variants")).isZero();

            // SKU là duy nhất toàn hệ thống, kể cả giữa 2 sản phẩm khác nhau
            post("/api/staff/products", admin,
                    productBody("Áo 3", 100_000, cat, null, List.of(variant("SKU-X", "M", "Đen"))),
                    201);
            post("/api/staff/products", admin,
                    productBody("Áo 4", 100_000, cat, null, List.of(variant("sku-x", "M", "Đen"))), 409);
        }

        @Test
        void taoSanPham_trungTenThiSlugTangSo() {
            long cat = category(admin, "Áo", null);
            JsonNode a = createProduct("Áo thun", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            JsonNode b = createProduct("Áo thun", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            JsonNode c = createProduct("ÁO THUN", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            assertThat(a.get("slug").asText()).isEqualTo("ao-thun");
            assertThat(b.get("slug").asText()).isEqualTo("ao-thun-2");
            assertThat(c.get("slug").asText()).isEqualTo("ao-thun-3");
        }

        @Test
        void suaSanPham_slugGiuNguyen_boQuaBienTheTrongBody() {
            long cat = category(admin, "Áo", null);
            long cat2 = category(admin, "Quần", null);
            long nike = brand("Nike");
            JsonNode p = createProduct("Áo cũ", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            long id = p.get("id").asLong();

            Map<String, Object> body = productBody("Áo mới", 250_000, cat2, nike,
                    List.of(variant("MOI-1", "XL", "Hồng"))); // biến thể trong body khi sửa bị bỏ qua
            body.put("gender", "WOMEN");
            body.put("sportType", "Yoga");
            JsonNode r = put("/api/staff/products/" + id, admin, body, 200);

            assertThat(r.get("name").asText()).isEqualTo("Áo mới");
            assertThat(r.get("slug").asText()).isEqualTo("ao-cu");
            assertThat(r.get("price").asLong()).isEqualTo(250_000);
            assertThat(r.get("categoryId").asLong()).isEqualTo(cat2);
            assertThat(r.get("brandName").asText()).isEqualTo("Nike");
            assertThat(r.get("gender").asText()).isEqualTo("WOMEN");
            assertThat(r.get("sportType").asText()).isEqualTo("Yoga");
            assertThat(r.get("variants")).hasSize(1);
            assertThat(r.at("/variants/0/size").asText()).isEqualTo("M");
        }

        @Test
        void suaSanPham_saiDuLieu() {
            long cat = category(admin, "Áo", null);
            long id = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();
            List<Map<String, String>> none = List.of();

            put("/api/staff/products/999999", admin, productBody("Áo", 1, cat, null, none), 404);
            put("/api/staff/products/" + id, admin, productBody("Áo", 1, 999_999L, null, none), 404);
            put("/api/staff/products/" + id, admin, productBody("Áo", 1, cat, 999_999L, none), 404);
            put("/api/staff/products/" + id, admin, productBody("Áo", -5, cat, null, none), 400);
            assertThat(staffDetail(id).get("price").asLong()).isEqualTo(100_000); // không bị đổi
        }

        @Test
        void anHienSanPham_khachKhongThayHangDaAn_nhanVienVanThay() {
            long cat = category(admin, "Áo", null);
            JsonNode p = createProduct("Áo ẩn hiện", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            long id = p.get("id").asLong();
            String slug = p.get("slug").asText();

            assertThat(put("/api/staff/products/" + id + "/active", admin, Map.of("active", false), 200)
                    .get("active").asBoolean()).isFalse();

            get("/api/products/" + slug, null, 404); // khách không xem được chi tiết
            assertThat(get("/api/products", null, 200).get("content")).isEmpty();
            JsonNode staffList = get("/api/staff/products", admin, 200);
            assertThat(staffList.get("content")).hasSize(1); // nhân viên vẫn thấy
            assertThat(staffList.at("/content/0/active").asBoolean()).isFalse();
            assertThat(staffDetail(id).get("active").asBoolean()).isFalse();

            put("/api/staff/products/" + id + "/active", admin, Map.of("active", true), 200);
            get("/api/products/" + slug, null, 200);
            assertThat(get("/api/products", null, 200).get("content")).hasSize(1);

            put("/api/staff/products/999999/active", admin, Map.of("active", false), 404);
        }

        @Test
        void chiTietSanPham_theoSlug_congKhai_slugSaiThi404() {
            long cat = category(admin, "Áo", null);
            long nike = brand("Nike");
            JsonNode p = createProduct("Áo chi tiết", 100_000, cat, nike, "MEN", "Gym", "M/Đen", "L/Trắng");

            JsonNode d = get("/api/products/" + p.get("slug").asText(), null, 200);
            assertThat(d.get("id").asLong()).isEqualTo(p.get("id").asLong());
            assertThat(d.get("brandName").asText()).isEqualTo("Nike");
            assertThat(d.get("categoryName").asText()).isEqualTo("Áo");
            assertThat(d.get("variants")).hasSize(2);

            get("/api/products/khong-ton-tai", null, 404);
            get("/api/staff/products/999999", admin, 404);
        }

        // ======================= Biến thể =======================

        @Test
        void themBienThe_thanhCong_chuanHoa_tonKhoBang0() {
            long cat = category(admin, "Áo", null);
            long id = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();

            JsonNode v = post("/api/staff/products/" + id + "/variants", admin, variant(" ao-xl-do ", "xl", "Đỏ"), 201);
            assertThat(v.get("sku").asText()).isEqualTo("AO-XL-DO");
            assertThat(v.get("size").asText()).isEqualTo("XL");
            assertThat(v.get("stockQuantity").asInt()).isZero();
            assertThat(v.get("active").asBoolean()).isTrue();
            assertThat(staffDetail(id).get("variants")).hasSize(2);
        }

        @Test
        void themBienThe_trungSkuHoacTrungSizeMau_409_sanPhamKhongTonTai_404() {
            long cat = category(admin, "Áo", null);
            JsonNode a = createProduct("Áo A", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            JsonNode b = createProduct("Áo B", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            long idA = a.get("id").asLong();
            String skuB = b.at("/variants/0/sku").asText();

            post("/api/staff/products/" + idA + "/variants", admin, variant(skuB.toLowerCase(), "S", "Xanh"), 409); // SKU
                                                                                                                    // của
                                                                                                                    // SP
                                                                                                                    // khác
            post("/api/staff/products/" + idA + "/variants", admin, variant("MOI", "m", "Đen"), 409); // size+màu có rồi
            post("/api/staff/products/" + idA + "/variants", admin, variant("MOI", "M", "Trắng"), 201); // khác màu thì
                                                                                                        // được
            post("/api/staff/products/" + idA + "/variants", admin, variant("", "M", "Trắng"), 400);
            post("/api/staff/products/" + idA + "/variants", admin, variant("S".repeat(51), "M", "Tím"), 400);
            post("/api/staff/products/999999/variants", admin, variant("ZZ", "M", "Đen"), 404);
        }

        @Test
        void suaBienThe_doiSkuSizeMau_khongDungDenTonKho() {
            long cat = category(admin, "Áo", null);
            JsonNode p = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen", "L/Đen");
            long v1 = p.at("/variants/0/id").asLong();
            long v2 = p.at("/variants/1/id").asLong();
            String sku2 = p.at("/variants/1/sku").asText();
            stock(admin, v1, 7);

            JsonNode r = put("/api/staff/variants/" + v1, admin,
                    Map.of("sku", "new-sku", "size", "xxl", "color", "Xám", "active", true), 200);
            assertThat(r.get("sku").asText()).isEqualTo("NEW-SKU");
            assertThat(r.get("size").asText()).isEqualTo("XXL");
            assertThat(r.get("color").asText()).isEqualTo("Xám");
            assertThat(r.get("stockQuantity").asInt()).isEqualTo(7);
            assertThat(stockOf(v1)).isEqualTo(7);

            // giữ nguyên SKU của chính mình thì không bị coi là trùng
            put("/api/staff/variants/" + v1, admin,
                    Map.of("sku", "NEW-SKU", "size", "XXL", "color", "Xám", "active", true),
                    200);
            // trùng SKU của biến thể khác
            put("/api/staff/variants/" + v1, admin, Map.of("sku", sku2, "size", "XXL", "color", "Xám", "active", true),
                    409);
            // trùng cặp size + màu của biến thể khác cùng sản phẩm
            put("/api/staff/variants/" + v1, admin,
                    Map.of("sku", "NEW-SKU", "size", "l", "color", "Đen", "active", true),
                    409);
            put("/api/staff/variants/999999", admin, Map.of("sku", "A", "size", "M", "color", "Đen", "active", true),
                    404);
            put("/api/staff/variants/" + v2, admin, Map.of("sku", "", "size", "M", "color", "Đen", "active", true),
                    400);
            assertLedgerConsistent();
        }

        @Test
        void tatBienThe_khachKhongThayNhungNhanVienVanThay() {
            long cat = category(admin, "Áo", null);
            JsonNode p = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen", "L/Đen");
            long v1 = p.at("/variants/0/id").asLong();
            put("/api/staff/variants/" + v1, admin,
                    Map.of("sku", p.at("/variants/0/sku").asText(), "size", "M", "color", "Đen", "active", false), 200);

            assertThat(get("/api/products/" + p.get("slug").asText(), null, 200).get("variants")).hasSize(1);
            assertThat(staffDetail(p.get("id").asLong()).get("variants")).hasSize(2);
        }

        // ======================= Ảnh sản phẩm =======================

        @Test
        void anhDauTienLuonLaAnhChinh_anhSauChiLaAnhChinhKhiYeuCau() {
            long cat = category(admin, "Áo", null);
            long id = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();

            JsonNode i1 = uploadOk(id, false); // dù main=false, ảnh đầu tiên vẫn là ảnh chính
            assertThat(i1.get("main").asBoolean()).isTrue();
            assertThat(i1.get("url").asText()).startsWith("/uploads/").endsWith(".png");

            JsonNode i2 = uploadOk(id, null);
            assertThat(i2.get("main").asBoolean()).isFalse();

            JsonNode i3 = uploadOk(id, true); // main=true: chuyển ảnh chính sang ảnh này
            assertThat(i3.get("main").asBoolean()).isTrue();

            JsonNode imgs = staffDetail(id).get("images");
            assertThat(imgs).hasSize(3);
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE product_id = ? AND is_main", id)).isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE id = ? AND is_main", i3.get("id").asLong()))
                    .isEqualTo(1);
            assertThat(fileOf(i1.get("url").asText())).exists(); // file được ghi xuống đĩa
        }

        @Test
        void dapAnhChinh_hienTrenDanhSachVaChiTietCongKhai() {
            long cat = category(admin, "Áo", null);
            JsonNode p = createProduct("Áo có ảnh", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            long id = p.get("id").asLong();
            createProduct("Áo không ảnh", 100_000, cat, null, "MEN", "Gym", "M/Đen");

            uploadOk(id, null);
            String main = uploadOk(id, true).get("url").asText();

            JsonNode list = get("/api/products", null, 200);
            assertThat(node(list.get("content"), "Áo có ảnh").get("mainImageUrl").asText()).isEqualTo(main);
            assertThat(node(list.get("content"), "Áo không ảnh").path("mainImageUrl").isNull()).isTrue();
            assertThat(get("/api/products/" + p.get("slug").asText(), null, 200).get("images")).hasSize(2);
        }

        @Test
        void doiAnhChinh_chiMotAnhChinhTaiMotThoiDiem() {
            long cat = category(admin, "Áo", null);
            long id = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();
            long i1 = uploadOk(id, null).get("id").asLong();
            long i2 = uploadOk(id, null).get("id").asLong();

            expect(204, call(HttpMethod.PUT, "/api/staff/products/" + id + "/images/" + i2 + "/main", admin, null));
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE product_id = ? AND is_main", id)).isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE id = ? AND is_main", i2)).isEqualTo(1);
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE id = ? AND is_main", i1)).isZero();

            expect(404, call(HttpMethod.PUT, "/api/staff/products/" + id + "/images/999999/main", admin, null));
        }

        @Test
        void xoaAnh_xoaCaFileTrenDia_xoaAnhChinhThiAnhConLaiDauTienLenThay() {
            long cat = category(admin, "Áo", null);
            long id = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();
            JsonNode i1 = uploadOk(id, null); // chính
            JsonNode i2 = uploadOk(id, null);
            JsonNode i3 = uploadOk(id, null);
            Path f1 = fileOf(i1.get("url").asText());
            assertThat(f1).exists();

            delete("/api/staff/products/" + id + "/images/" + i2.get("id").asLong(), admin, 204); // xóa ảnh phụ
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE id = ? AND is_main", i1.get("id").asLong()))
                    .isEqualTo(1); // ảnh chính không đổi

            delete("/api/staff/products/" + id + "/images/" + i1.get("id").asLong(), admin, 204); // xóa ảnh chính
            assertThat(f1).doesNotExist();
            assertThat(count("SELECT COUNT(*) FROM product_images WHERE id = ? AND is_main", i3.get("id").asLong()))
                    .isEqualTo(1); // ảnh còn lại được chọn làm chính

            delete("/api/staff/products/" + id + "/images/" + i3.get("id").asLong(), admin, 204); // xóa nốt: không lỗi
            assertThat(staffDetail(id).get("images")).isEmpty();
            delete("/api/staff/products/" + id + "/images/" + i3.get("id").asLong(), admin, 404);
        }

        @Test
        void anhCuaSanPhamKhac_khongThaoTacDuoc() {
            long cat = category(admin, "Áo", null);
            long a = createProduct("Áo A", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();
            long b = createProduct("Áo B", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();
            long imgOfA = uploadOk(a, null).get("id").asLong();

            expect(404, call(HttpMethod.PUT, "/api/staff/products/" + b + "/images/" + imgOfA + "/main", admin, null));
            delete("/api/staff/products/" + b + "/images/" + imgOfA, admin, 404);
            assertThat(staffDetail(a).get("images")).hasSize(1);
        }

        @Test
        void taiAnh_chiNhanJpgPngWebp_vaPhaiThatSuLaAnh() {
            long cat = category(admin, "Áo", null);
            long id = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen").get("id").asLong();

            expect(400, upload(id, admin, "text/plain", png(), null)); // sai loại
            expect(400, upload(id, admin, "application/pdf", png(), null));
            expect(400, upload(id, admin, "image/png",
                    "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8), null)); // khai là PNG nhưng nội dung
                                                                                          // giả
            expect(400, upload(id, admin, "image/png", new byte[] { (byte) 0x89, 'P', 'N', 'G' }, null)); // quá ngắn
            expect(400, upload(id, admin, "image/png", new byte[0], null)); // rỗng
            assertThat(staffDetail(id).get("images")).isEmpty();

            byte[] jpeg = new byte[32];
            jpeg[0] = (byte) 0xFF;
            jpeg[1] = (byte) 0xD8;
            jpeg[2] = (byte) 0xFF;
            expect(201, upload(id, admin, "image/jpeg", jpeg, null));

            byte[] webp = new byte[32];
            System.arraycopy("RIFF".getBytes(StandardCharsets.US_ASCII), 0, webp, 0, 4);
            System.arraycopy("WEBP".getBytes(StandardCharsets.US_ASCII), 0, webp, 8, 4);
            expect(201, upload(id, admin, "image/webp", webp, null));
            assertThat(staffDetail(id).get("images")).hasSize(2);
        }

        @Test
        void taiAnh_sanPhamKhongTonTai_404() {
            expect(404, upload(999_999, admin, "image/png", png(), null));
        }

        // ======================= Tìm kiếm / lọc / sắp xếp / phân trang
        // =======================

        /** 4 sản phẩm mẫu: cây danh mục Áo > Áo thun, Quần, Giày; 2 thương hiệu. */
        private record Seed(long ao, long aoThun, long quan, long giay, long nike, long adidas) {
        }

        private Seed seed() {
            long ao = category(admin, "Áo", null);
            long aoThun = category(admin, "Áo thun", ao);
            long quan = category(admin, "Quần", null);
            long giay = category(admin, "Giày", null);
            long nike = brand("Nike");
            long adidas = brand("Adidas");

            JsonNode p1 = createProduct("Áo thun Nike Dri-FIT", 450_000, aoThun, nike, "MEN", "Chạy bộ", "M/Đen",
                    "L/Trắng");
            createProduct("Áo khoác Adidas", 900_000, ao, adidas, "WOMEN", "Gym", "S/Xám");
            JsonNode p3 = createProduct("Quần short Nike", 300_000, quan, nike, "MEN", "Gym", "M/Đen");
            createProduct("Giày chạy bộ", 1_500_000, giay, null, "UNISEX", "Chạy bộ", "42/Đen");
            stock(admin, p1.at("/variants/0/id").asLong(), 5); // Áo thun M/Đen còn hàng
            stock(admin, p3.at("/variants/0/id").asLong(), 3); // Quần short còn hàng
            return new Seed(ao, aoThun, quan, giay, nike, adidas);
        }

        /**
         * Gửi tham số bằng .param() (giá trị thô) để không phụ thuộc cách mã hóa URL.
         */
        private JsonNode search(String query) {
            try {
                var rb = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products")
                        .accept(org.springframework.http.MediaType.APPLICATION_JSON);
                if (!query.isEmpty()) {
                    for (String kv : query.split("&")) {
                        int i = kv.indexOf('=');
                        rb.param(i < 0 ? kv : kv.substring(0, i), i < 0 ? "" : kv.substring(i + 1));
                    }
                }
                return expect(200, mvc.perform(rb).andReturn());
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }

        @Test
        void timKiem_khongCanDangNhap_macDinhMoiNhatTruoc() {
            seed();
            JsonNode r = search("");
            assertThat(names(r)).containsExactly("Giày chạy bộ", "Quần short Nike", "Áo khoác Adidas",
                    "Áo thun Nike Dri-FIT");
            assertThat(r.get("totalElements").asLong()).isEqualTo(4);
        }

        @Test
        void timKiem_theoTuKhoa_khongPhanBietHoaThuong() {
            seed();
            assertThat(names(search("keyword=nike"))).containsExactlyInAnyOrder("Áo thun Nike Dri-FIT",
                    "Quần short Nike");
            assertThat(names(search("keyword=NIKE"))).hasSize(2);
            assertThat(names(search("keyword= short "))).containsExactly("Quần short Nike"); // cắt khoảng trắng
            assertThat(names(search("keyword=khongcogi"))).isEmpty();
            assertThat(names(search("keyword="))).hasSize(4); // từ khóa rỗng = không lọc
        }

        @Test
        void timKiem_theoDanhMuc_baoGomCaDanhMucCon() {
            Seed s = seed();
            assertThat(names(search("categoryId=" + s.ao()))).containsExactlyInAnyOrder("Áo thun Nike Dri-FIT",
                    "Áo khoác Adidas"); // "Áo" lấy cả "Áo thun"
            assertThat(names(search("categoryId=" + s.aoThun()))).containsExactly("Áo thun Nike Dri-FIT");
            assertThat(names(search("categoryId=" + s.quan()))).containsExactly("Quần short Nike");
            assertThat(names(search("categoryId=999999"))).isEmpty();
        }

        @Test
        void timKiem_theoThuongHieuGioiTinhMonTheThao() {
            Seed s = seed();
            assertThat(names(search("brandId=" + s.nike()))).hasSize(2);
            assertThat(names(search("brandId=" + s.adidas()))).containsExactly("Áo khoác Adidas");

            assertThat(names(search("gender=MEN"))).containsExactlyInAnyOrder("Áo thun Nike Dri-FIT",
                    "Quần short Nike");
            assertThat(names(search("gender=men"))).hasSize(2); // gender không phân biệt hoa thường
            assertThat(names(search("gender=WOMEN"))).containsExactly("Áo khoác Adidas");
            assertThat(names(search("gender=KIDS"))).isEmpty();

            assertThat(names(search("sportType=Gym"))).containsExactlyInAnyOrder("Áo khoác Adidas", "Quần short Nike");
            assertThat(names(search("sportType=gym"))).hasSize(2);
            assertThat(names(search("sportType=" + enc("Chạy bộ")))).containsExactlyInAnyOrder("Áo thun Nike Dri-FIT",
                    "Giày chạy bộ");
        }

        @Test
        void timKiem_theoKhoangGia_baoGomHaiDau() {
            seed();
            assertThat(names(search("minPrice=450000&maxPrice=900000"))).containsExactlyInAnyOrder(
                    "Áo thun Nike Dri-FIT", "Áo khoác Adidas");
            assertThat(names(search("minPrice=1000000"))).containsExactly("Giày chạy bộ");
            assertThat(names(search("maxPrice=300000"))).containsExactly("Quần short Nike");
            assertThat(names(search("minPrice=2000000"))).isEmpty();
        }

        @Test
        void timKiem_theoSizeVaMau_phaiCungMotBienTheConHoatDong() {
            seed();
            assertThat(names(search("size=M"))).containsExactlyInAnyOrder("Áo thun Nike Dri-FIT", "Quần short Nike");
            assertThat(names(search("size=m"))).hasSize(2); // size không phân biệt hoa thường
            assertThat(names(search("color=" + enc("Đen")))).containsExactlyInAnyOrder("Áo thun Nike Dri-FIT",
                    "Quần short Nike", "Giày chạy bộ");
            assertThat(names(search("size=L&color=" + enc("Trắng")))).containsExactly("Áo thun Nike Dri-FIT");
            // Áo thun có L (Trắng) và Đen (size M) nhưng KHÔNG có biến thể L/Đen
            assertThat(names(search("size=L&color=" + enc("Đen")))).isEmpty();
        }

        @Test
        void timKiem_bienTheDaTatKhongTinhKhiLocSize() {
            seed();
            JsonNode aoThun = node(search("keyword=thun").get("content"), "Áo thun Nike Dri-FIT");
            JsonNode detail = get("/api/products/" + aoThun.get("slug").asText(), null, 200);
            for (JsonNode v : detail.get("variants")) {
                if ("L".equals(v.get("size").asText())) {
                    put("/api/staff/variants/" + v.get("id").asLong(), admin,
                            Map.of("sku", v.get("sku").asText(), "size", "L", "color", "Trắng", "active", false), 200);
                }
            }
            assertThat(names(search("size=L"))).isEmpty();
            assertThat(names(search("size=M"))).contains("Áo thun Nike Dri-FIT");
        }

        @Test
        void timKiem_ketHopNhieuDieuKienLaPhepVa() {
            Seed s = seed();
            assertThat(names(search("brandId=" + s.nike() + "&gender=MEN&maxPrice=400000"))).containsExactly(
                    "Quần short Nike");
            assertThat(names(search("brandId=" + s.adidas() + "&gender=MEN"))).isEmpty();
            assertThat(names(search("keyword=nike&categoryId=" + s.ao() + "&size=M&color=" + enc("Đen"))))
                    .containsExactly(
                            "Áo thun Nike Dri-FIT");
        }

        @Test
        void timKiem_coTrangThaiConHangVaTenThuongHieu() {
            seed();
            JsonNode c = search("").get("content");
            assertThat(node(c, "Áo thun Nike Dri-FIT").get("inStock").asBoolean()).isTrue();
            assertThat(node(c, "Quần short Nike").get("inStock").asBoolean()).isTrue();
            assertThat(node(c, "Áo khoác Adidas").get("inStock").asBoolean()).isFalse(); // tồn kho 0
            assertThat(node(c, "Giày chạy bộ").get("inStock").asBoolean()).isFalse();
            assertThat(node(c, "Áo khoác Adidas").get("brandName").asText()).isEqualTo("Adidas");
            assertThat(node(c, "Giày chạy bộ").path("brandName").isNull()).isTrue();
        }

        @Test
        void timKiem_heTonKhoVeKhong_thiHetHang() {
            long cat = category(admin, "Áo", null);
            JsonNode p = createProduct("Áo sắp hết", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            long v = p.at("/variants/0/id").asLong();
            stock(admin, v, 1);
            assertThat(search("").at("/content/0/inStock").asBoolean()).isTrue();

            post("/api/staff/inventory/adjust", admin, Map.of("variantId", v, "delta", -1, "note", "kiểm kê"), 200);
            assertThat(search("").at("/content/0/inStock").asBoolean()).isFalse();
        }

        @Test
        void sapXep_theoGiaTangGiamDan() {
            seed();
            assertThat(names(search("sort=price_asc"))).containsExactly("Quần short Nike", "Áo thun Nike Dri-FIT",
                    "Áo khoác Adidas", "Giày chạy bộ");
            assertThat(names(search("sort=price_desc"))).containsExactly("Giày chạy bộ", "Áo khoác Adidas",
                    "Áo thun Nike Dri-FIT", "Quần short Nike");
            assertThat(names(search("sort=khong-hop-le"))).hasSize(4); // sort lạ => mặc định (mới nhất)
        }

        @Test
        void sapXep_theoTen() {
            long cat = category(admin, "Áo", null);
            createProduct("Charlie", 1, cat, null, "MEN", "Gym", "M/Đen");
            createProduct("Alpha", 1, cat, null, "MEN", "Gym", "M/Đen");
            createProduct("Bravo", 1, cat, null, "MEN", "Gym", "M/Đen");
            assertThat(names(search("sort=name"))).containsExactly("Alpha", "Bravo", "Charlie");
        }

        @Test
        void sapXep_theoDanhGia_caoTruocRoiDenSoLuotDanhGia() {
            long cat = category(admin, "Áo", null);
            createProduct("Thấp", 1, cat, null, "MEN", "Gym", "M/Đen");
            createProduct("Cao ít lượt", 1, cat, null, "MEN", "Gym", "M/Đen");
            createProduct("Cao nhiều lượt", 1, cat, null, "MEN", "Gym", "M/Đen");
            jdbc.update("UPDATE products SET rating_avg = 3.0, review_count = 10 WHERE name = 'Thấp'");
            jdbc.update("UPDATE products SET rating_avg = 5.0, review_count = 1 WHERE name = 'Cao ít lượt'");
            jdbc.update("UPDATE products SET rating_avg = 5.0, review_count = 8 WHERE name = 'Cao nhiều lượt'");

            assertThat(names(search("sort=rating"))).containsExactly("Cao nhiều lượt", "Cao ít lượt", "Thấp");
        }

        @Test
        void phanTrang_tongSoTrangVaGioiHan() {
            long cat = category(admin, "Áo", null);
            for (int i = 1; i <= 5; i++)
                createProduct("SP " + i, i * 1000, cat, null, "MEN", "Gym", "M/Đen");

            JsonNode p0 = search("sort=price_asc&limit=2&page=0");
            assertThat(names(p0)).containsExactly("SP 1", "SP 2");
            assertThat(p0.get("totalElements").asLong()).isEqualTo(5);
            assertThat(p0.get("totalPages").asInt()).isEqualTo(3);
            assertThat(p0.get("last").asBoolean()).isFalse();

            JsonNode p2 = search("sort=price_asc&limit=2&page=2");
            assertThat(names(p2)).containsExactly("SP 5");
            assertThat(p2.get("last").asBoolean()).isTrue();

            assertThat(search("limit=2&page=9").get("content")).isEmpty(); // quá trang cuối
            assertThat(search("page=-3").get("page").asInt()).isZero(); // trang âm => trang 0
            assertThat(search("limit=0").get("size").asInt()).isEqualTo(1); // tối thiểu 1
            assertThat(search("limit=1000").get("size").asInt()).isEqualTo(50); // tối đa 50
            assertThat(search("").get("size").asInt()).isEqualTo(12); // mặc định 12
        }

        @Test
        void timKiem_thamSoSaiKieu_400() {
            get("/api/products?minPrice=abc", null, 400);
            get("/api/products?categoryId=abc", null, 400);
            get("/api/products?page=abc", null, 400);
        }

        @Test
        void nhanVienXemDanhSach_coLocTheoTuKhoaDanhMucGia_vaSapXep() {
            Seed s = seed();
            JsonNode r = get("/api/staff/products?keyword=nike&sort=price_desc", admin, 200);
            assertThat(names(r)).containsExactly("Áo thun Nike Dri-FIT", "Quần short Nike");
            assertThat(names(get("/api/staff/products?categoryId=" + s.ao(), admin, 200))).hasSize(2);
            assertThat(names(get("/api/staff/products?minPrice=800000", admin, 200))).hasSize(2);
            assertThat(get("/api/staff/products", admin, 200).get("size").asInt()).isEqualTo(20); // mặc định 20
        }

        // ======================= Phân quyền =======================

        @Test
        void khongCoTokenThi401_khachHangThi403_choMoiThaoTacQuanLyCatalog() {
            long cat = category(admin, "Áo", null);
            JsonNode p = createProduct("Áo", 100_000, cat, null, "MEN", "Gym", "M/Đen");
            long pid = p.get("id").asLong();
            long vid = p.at("/variants/0/id").asLong();
            long bid = brand("Nike");
            Session customer = newCustomer();

            Object[][] apis = {
                    { HttpMethod.POST, "/api/staff/categories", Map.of("name", "X") },
                    { HttpMethod.PUT, "/api/staff/categories/" + cat, Map.of("name", "X") },
                    { HttpMethod.DELETE, "/api/staff/categories/" + cat, null },
                    { HttpMethod.POST, "/api/staff/brands", Map.of("name", "X") },
                    { HttpMethod.PUT, "/api/staff/brands/" + bid, Map.of("name", "X") },
                    { HttpMethod.DELETE, "/api/staff/brands/" + bid, null },
                    { HttpMethod.GET, "/api/staff/products", null },
                    { HttpMethod.GET, "/api/staff/products/" + pid, null },
                    { HttpMethod.POST, "/api/staff/products",
                            productBody("X", 1, cat, null, List.of(variant("Q", "M", "Đen"))) },
                    { HttpMethod.PUT, "/api/staff/products/" + pid, productBody("X", 1, cat, null, List.of()) },
                    { HttpMethod.PUT, "/api/staff/products/" + pid + "/active", Map.of("active", false) },
                    { HttpMethod.POST, "/api/staff/products/" + pid + "/variants", variant("Q2", "S", "Đỏ") },
                    { HttpMethod.PUT, "/api/staff/variants/" + vid,
                            Map.of("sku", "Q3", "size", "M", "color", "Đen", "active", true) },
                    { HttpMethod.PUT, "/api/staff/products/" + pid + "/images/1/main", null },
                    { HttpMethod.DELETE, "/api/staff/products/" + pid + "/images/1", null },
            };
            for (Object[] a : apis) {
                String desc = a[0] + " " + a[1];
                assertThat(status(call((HttpMethod) a[0], (String) a[1], null, a[2]))).as("không token: " + desc)
                        .isEqualTo(401);
                assertThat(status(call((HttpMethod) a[0], (String) a[1], customer.token(), a[2])))
                        .as("khách hàng: " + desc).isEqualTo(403);
            }
            assertThat(status(upload(pid, null, "image/png", png(), null))).isEqualTo(401);
            assertThat(status(upload(pid, customer.token(), "image/png", png(), null))).isEqualTo(403);

            // dữ liệu không bị đụng tới
            assertThat(staffDetail(pid).get("name").asText()).isEqualTo("Áo");
            assertThat(count("SELECT COUNT(*) FROM brands")).isEqualTo(1);
        }

        @Test
        void nhanVien_quanLyDuocCatalog() {
            Session u = newCustomer();
            put("/api/admin/users/" + u.id() + "/role", admin, Map.of("role", "STAFF"), 200);
            String staff = u.token();

            long cat = post("/api/staff/categories", staff, Map.of("name", "Áo"), 201).get("id").asLong();
            post("/api/staff/brands", staff, Map.of("name", "Nike"), 201);
            JsonNode p = post("/api/staff/products", staff,
                    productBody("Áo NV", 100_000, cat, null, List.of(variant("NV1", "M", "Đen"))), 201);
            put("/api/staff/products/" + p.get("id").asLong() + "/active", staff, Map.of("active", false), 200);
            get("/api/staff/products", staff, 200);
        }
    }

    // ======================= ShopInfoIT.java =======================
    /**
     * Thông tin shop (tên, SĐT, phí ship) lấy từ bảng settings, công khai cho
     * khách.
     */
    @Nested
    class ShopInfoIT {

        @AfterEach
        void restore() {
            jdbc.update("UPDATE settings SET setting_value = 'Sport Shop'  WHERE setting_key = 'SHOP_NAME'");
            jdbc.update("UPDATE settings SET setting_value = '0900000000' WHERE setting_key = 'SHOP_PHONE'");
        }

        @Test
        void thongTinShop_congKhaiKhongCanDangNhap_traGiaTriMacDinhTuCauHinh() {
            JsonNode r = get("/api/shop-info", null, 200);
            assertThat(r.get("name").asText()).isEqualTo("Sport Shop");
            assertThat(r.get("phone").asText()).isEqualTo("0900000000");
            assertThat(r.get("shippingFee").asLong()).isEqualTo(30_000);
            assertThat(r.get("freeShipThreshold").asLong()).isEqualTo(1_000_000);
        }

        @Test
        void doiCauHinh_thiThongTinShopDoiTheoNgayKhongCanKhoiDongLai() {
            jdbc.update("UPDATE settings SET setting_value = 'Shop Mới' WHERE setting_key = 'SHOP_NAME'");
            jdbc.update("UPDATE settings SET setting_value = '25000'    WHERE setting_key = 'SHIPPING_FEE'");
            jdbc.update("UPDATE settings SET setting_value = '500000'   WHERE setting_key = 'FREE_SHIP_THRESHOLD'");

            JsonNode r = get("/api/shop-info", null, 200);
            assertThat(r.get("name").asText()).isEqualTo("Shop Mới");
            assertThat(r.get("shippingFee").asLong()).isEqualTo(25_000);
            assertThat(r.get("freeShipThreshold").asLong()).isEqualTo(500_000);
        }

        @Test
        void phiShipTrenShopInfo_khopVoiPhiShipKhiDatHang() {
            jdbc.update("UPDATE settings SET setting_value = '45000' WHERE setting_key = 'SHIPPING_FEE'");
            String admin = adminToken();
            Prod p = createProduct(admin, "Áo ship", 100_000, null, "M/Đen");
            stock(admin, p.variants().get(0), 5);
            Buyer b = newBuyer();
            addToCart(b.token(), p.variants().get(0), 1);

            long fee = get("/api/shop-info", null, 200).get("shippingFee").asLong();
            assertThat(placeCod(b).get("shippingFee").asLong()).isEqualTo(fee).isEqualTo(45_000);
        }
    }
}
