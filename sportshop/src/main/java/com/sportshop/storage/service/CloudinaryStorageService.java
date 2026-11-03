
package com.sportshop.storage.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.sportshop.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "cloudinary")
public class CloudinaryStorageService implements StorageService {

    private final Cloudinary cloudinary;
    private final String cloudName;

    public CloudinaryStorageService(
            @Value("${app.storage.cloudinary.cloud-name:}") String cloudName,
            @Value("${app.storage.cloudinary.api-key:}") String apiKey,
            @Value("${app.storage.cloudinary.api-secret:}") String apiSecret) {

        if (cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
            throw new IllegalStateException(
                    "Thiếu thông tin cấu hình Cloudinary");
        }

        this.cloudName = cloudName;

        this.cloudinary = new Cloudinary(ObjectUtils.asMap(
                "cloud_name", cloudName,
                "api_key", apiKey,
                "api_secret", apiSecret,
                "secure", true));
    }

    @Override
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Chưa chọn file");
        }

        String contentType = file.getContentType();

        if (!Map.of(
                "image/jpeg", true,
                "image/png", true,
                "image/webp", true).containsKey(contentType)) {
            throw new BusinessException(
                    "Chỉ chấp nhận ảnh JPG, PNG hoặc WEBP");
        }

        try {
            byte[] bytes = file.getBytes();

            if (!looksLikeImage(bytes)) {
                throw new BusinessException("File không phải ảnh hợp lệ");
            }

            String publicId = "sportshop/products/" + UUID.randomUUID();

            Map<?, ?> result = cloudinary.uploader().upload(
                    bytes,
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            "resource_type", "image"));

            return (String) result.get("secure_url");

        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được file ảnh", e);
        } catch (Exception e) {
            log.error("Upload ảnh lên Cloudinary thất bại", e);
            throw new IllegalStateException(
                    "Không upload được ảnh lên Cloudinary", e);
        }
    }

    @Override
    public void delete(String url) {
        if (url == null || url.isBlank()) {
            return;
        }

        try {
            URI uri = URI.create(url);

            if (!("res.cloudinary.com".equalsIgnoreCase(uri.getHost()))) {
                return;
            }

            String path = uri.getPath();
            String prefix = "/" + cloudName + "/image/upload/";

            if (!path.startsWith(prefix)) {
                return;
            }

            String publicId = path.substring(prefix.length());

            // Bỏ version v123456789/ nếu có
            if (publicId.matches("^v[0-9]+/.*")) {
                publicId = publicId.replaceFirst("^v[0-9]+/", "");
            }

            // Bỏ phần mở rộng ảnh
            publicId = publicId.replaceFirst("\\.[^.]+$", "");

            if (!publicId.startsWith("sportshop/products/")) {
                return;
            }

            cloudinary.uploader().destroy(
                    publicId,
                    ObjectUtils.asMap("resource_type", "image"));

        } catch (Exception e) {
            log.warn("Không xóa được ảnh Cloudinary: {}", url, e);
        }
    }

    private boolean looksLikeImage(byte[] h) {
        if (h.length < 12) {
            return false;
        }

        boolean jpeg = (h[0] & 0xFF) == 0xFF
                && (h[1] & 0xFF) == 0xD8
                && (h[2] & 0xFF) == 0xFF;

        boolean png = (h[0] & 0xFF) == 0x89
                && h[1] == 'P'
                && h[2] == 'N'
                && h[3] == 'G';

        boolean webp = h[0] == 'R'
                && h[1] == 'I'
                && h[2] == 'F'
                && h[3] == 'F'
                && h[8] == 'W'
                && h[9] == 'E'
                && h[10] == 'B'
                && h[11] == 'P';

        return jpeg || png || webp;
    }
}
