
package com.sportshop.review.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.sportshop.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "cloudinary")
public class ReviewCloudinaryService {

    private final Cloudinary cloudinary;

    public ReviewCloudinaryService(
            @Value("${app.storage.cloudinary.cloud-name:}") String cloudName,
            @Value("${app.storage.cloudinary.api-key:}") String apiKey,
            @Value("${app.storage.cloudinary.api-secret:}") String apiSecret) {

        if (cloudName.isBlank()
                || apiKey.isBlank()
                || apiSecret.isBlank()) {
            throw new IllegalStateException(
                    "Thiếu cấu hình Cloudinary");
        }

        cloudinary = new Cloudinary(ObjectUtils.asMap(
                "cloud_name", cloudName,
                "api_key", apiKey,
                "api_secret", apiSecret,
                "secure", true));
    }

    public UploadedReviewMedia upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Chưa chọn tệp");
        }

        String contentType = file.getContentType();

        boolean image = "image/jpeg".equals(contentType)
                || "image/png".equals(contentType)
                || "image/webp".equals(contentType);

        boolean video = "video/mp4".equals(contentType)
                || "video/webm".equals(contentType);

        if (!image && !video) {
            throw new BusinessException(
                    "Chỉ hỗ trợ JPG, PNG, WebP, MP4 hoặc WebM");
        }

        long maxSize = image
                ? 5L * 1024 * 1024
                : 50L * 1024 * 1024;

        if (file.getSize() > maxSize) {
            throw new BusinessException(
                    image
                            ? "Ảnh không được vượt quá 5 MB"
                            : "Video không được vượt quá 50 MB");
        }

        try {
            byte[] bytes = file.getBytes();

            if (!validSignature(bytes, contentType)) {
                throw new BusinessException(
                        "Nội dung tệp không đúng định dạng");
            }

            String publicId = "sportshop/reviews/" + UUID.randomUUID();

            String resourceType = video ? "video" : "image";

            Map<?, ?> result = cloudinary.uploader().upload(
                    bytes,
                    ObjectUtils.asMap(
                            "public_id", publicId,
                            "resource_type", resourceType,
                            "overwrite", false));

            return new UploadedReviewMedia(
                    (String) result.get("secure_url"),
                    video ? "VIDEO" : "IMAGE");

        } catch (IOException e) {
            log.error("Không đọc được tệp đánh giá", e);
            throw new IllegalStateException(
                    "Không đọc được tệp đánh giá", e);
        }
    }

    private boolean validSignature(byte[] b, String type) {
        if (b == null || b.length < 12)
            return false;

        if ("image/jpeg".equals(type)) {
            return (b[0] & 0xff) == 0xff
                    && (b[1] & 0xff) == 0xd8
                    && (b[2] & 0xff) == 0xff;
        }

        if ("image/png".equals(type)) {
            return (b[0] & 0xff) == 0x89
                    && b[1] == 'P'
                    && b[2] == 'N'
                    && b[3] == 'G';
        }

        if ("image/webp".equals(type)) {
            return b[0] == 'R'
                    && b[1] == 'I'
                    && b[2] == 'F'
                    && b[3] == 'F'
                    && b[8] == 'W'
                    && b[9] == 'E'
                    && b[10] == 'B'
                    && b[11] == 'P';
        }

        if ("video/mp4".equals(type)) {
            return b[4] == 'f'
                    && b[5] == 't'
                    && b[6] == 'y'
                    && b[7] == 'p';
        }

        if ("video/webm".equals(type)) {
            return (b[0] & 0xff) == 0x1a
                    && (b[1] & 0xff) == 0x45
                    && (b[2] & 0xff) == 0xdf
                    && (b[3] & 0xff) == 0xa3;
        }

        return false;
    }

    public record UploadedReviewMedia(
            String url,
            String type) {
    }
}
