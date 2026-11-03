package com.sportshop.payment.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Component
public class VnPayGateway {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Value("${app.vnpay.tmn-code}")
    private String tmnCode;
    @Value("${app.vnpay.hash-secret}")
    private String hashSecret;
    @Value("${app.vnpay.pay-url}")
    private String payUrl;
    @Value("${app.vnpay.return-url}")
    private String returnUrl;

    public String buildPaymentUrl(Long paymentId, BigDecimal amount, String orderCode,
            String ip, LocalDateTime expireAt) {
        return buildPaymentUrl(paymentId, amount, orderCode, ip, expireAt, null);
    }

    /**
     * bankCode: VNPAYQR | VNBANK | INTCARD. Để null hoặc rỗng thì khách tự chọn
     * trên trang VNPay.
     */
    public String buildPaymentUrl(Long paymentId, BigDecimal amount, String orderCode,
            String ip, LocalDateTime expireAt, String bankCode) {
        Map<String, String> p = new TreeMap<>();
        p.put("vnp_Version", "2.1.0");
        p.put("vnp_Command", "pay");
        p.put("vnp_TmnCode", tmnCode);
        p.put("vnp_Amount", String.valueOf(amount.longValueExact() * 100));
        p.put("vnp_CurrCode", "VND");
        p.put("vnp_TxnRef", String.valueOf(paymentId));
        p.put("vnp_OrderInfo", "Thanh toan don hang " + orderCode);
        p.put("vnp_OrderType", "other");
        p.put("vnp_Locale", "vn");
        p.put("vnp_ReturnUrl", returnUrl);
        p.put("vnp_IpAddr", ip);
        p.put("vnp_CreateDate", LocalDateTime.now().format(FMT));
        p.put("vnp_ExpireDate", expireAt.format(FMT));
        if (bankCode != null && !bankCode.isBlank()) {
            p.put("vnp_BankCode", bankCode.trim()); // nằm trong Map nên tự được đưa vào chữ ký
        }

        String query = encodeJoin(p);
        return payUrl + "?" + query + "&vnp_SecureHash=" + hmacSha512(hashSecret, query);
    }

    /**
     * Kiểm tra dữ liệu VNPay trả về có đúng chữ ký không (chống giả mạo callback).
     */
    public boolean verify(Map<String, String> params) {
        String received = params.get("vnp_SecureHash");
        if (received == null)
            return false;

        Map<String, String> fields = new TreeMap<>();
        params.forEach((k, v) -> {
            if (k.startsWith("vnp_") && !k.equals("vnp_SecureHash") && !k.equals("vnp_SecureHashType")
                    && v != null && !v.isEmpty()) {
                fields.put(k, v);
            }
        });
        String calculated = hmacSha512(hashSecret, encodeJoin(fields));
        return MessageDigest.isEqual(calculated.getBytes(StandardCharsets.UTF_8),
                received.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    private String encodeJoin(Map<String, String> sorted) {
        return sorted.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.US_ASCII) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.US_ASCII))
                .collect(Collectors.joining("&"));
    }

    private String hmacSha512(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            StringBuilder sb = new StringBuilder();
            for (byte b : mac.doFinal(data.getBytes(StandardCharsets.UTF_8))) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Không tính được chữ ký VNPay", e);
        }
    }
}