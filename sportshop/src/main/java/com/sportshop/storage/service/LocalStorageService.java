package com.sportshop.storage.service;

import com.sportshop.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private static final String PREFIX = "/uploads/";
    private static final Map<String, String> TYPES = Map.of("image/jpeg", ".jpg", "image/png", ".png", "image/webp",
            ".webp");

    private final Path root;

    public LocalStorageService(@Value("${app.storage.dir:uploads}") String dir) throws IOException {
        this.root = Paths.get(dir).toAbsolutePath().normalize();
        Files.createDirectories(root);
    }

    @Override
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty())
            throw new BusinessException("Chưa chọn file");

        String ext = TYPES.get(file.getContentType());
        if (ext == null)
            throw new BusinessException("Chỉ chấp nhận ảnh JPG, PNG hoặc WEBP");

        try {
            // Header Content-Type do client tự khai nên có thể giả; kiểm tra thêm vài byte
            // đầu của file
            byte[] head = new byte[12];
            try (InputStream in = file.getInputStream()) {
                if (in.read(head) < 12 || !looksLikeImage(head)) {
                    throw new BusinessException("File không phải ảnh hợp lệ");
                }
            }
            String name = UUID.randomUUID() + ext; // tên ngẫu nhiên: không trùng, không lộ tên gốc
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, root.resolve(name));
            }
            return PREFIX + name;
        } catch (IOException e) {
            throw new IllegalStateException("Không lưu được file", e);
        }
    }

    @Override
    public void delete(String url) {
        if (url == null || !url.startsWith(PREFIX))
            return;
        String name = url.substring(PREFIX.length());
        if (name.contains("/") || name.contains("\\") || name.contains(".."))
            return; // chống path traversal
        try {
            Files.deleteIfExists(root.resolve(name));
        } catch (IOException e) {
            log.warn("Không xóa được file {}", name, e);
        }
    }

    private boolean looksLikeImage(byte[] h) {
        boolean jpeg = (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
        boolean png = (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
        boolean webp = h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
        return jpeg || png || webp;
    }
}