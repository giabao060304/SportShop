package com.sportshop.storage.service;

import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.blob.models.BlobHttpHeaders;
import com.azure.storage.blob.specialized.BlockBlobClient;
import com.sportshop.common.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "azure")
public class AzureBlobStorageService implements StorageService {

    private static final Map<String, String> TYPES = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "image/webp", ".webp");

    private final BlobContainerClient containerClient;
    private final String publicBaseUrl;

    public AzureBlobStorageService(
            @Value("${app.storage.azure.connection-string:}") String connectionString,
            @Value("${app.storage.azure.container:product-images}") String container,
            @Value("${app.storage.azure.public-base-url:}") String publicBaseUrl) {

        if (connectionString == null || connectionString.isBlank()) {
            throw new IllegalStateException("Thiếu app.storage.azure.connection-string để dùng Azure Blob Storage");
        }

        BlobServiceClient blobServiceClient = new BlobServiceClientBuilder()
                .connectionString(connectionString)
                .buildClient();

        this.containerClient = blobServiceClient.getBlobContainerClient(container);
        this.containerClient.createIfNotExists();
        this.publicBaseUrl = publicBaseUrl == null || publicBaseUrl.isBlank() ? "" : publicBaseUrl.replaceAll("/$", "");
    }

    @Override
    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Chưa chọn file");
        }

        String ext = TYPES.get(file.getContentType());
        if (ext == null) {
            throw new BusinessException("Chỉ chấp nhận ảnh JPG, PNG hoặc WEBP");
        }

        try (InputStream input = file.getInputStream()) {
            byte[] head = new byte[12];
            int read = input.read(head);
            if (read < 12 || !looksLikeImage(head)) {
                throw new BusinessException("File không phải ảnh hợp lệ");
            }
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được file ảnh", e);
        }

        String name = UUID.randomUUID() + ext;
        BlockBlobClient blob = containerClient.getBlobClient(name).getBlockBlobClient();

        try (InputStream input = file.getInputStream()) {
            blob.upload(input, file.getSize(), true);
            blob.setHttpHeaders(new BlobHttpHeaders().setContentType(file.getContentType()));
        } catch (IOException e) {
            throw new IllegalStateException("Không lưu được file lên Azure Blob", e);
        }

        return publicBaseUrl.isBlank() ? blob.getBlobUrl() : publicBaseUrl + "/" + name;
    }

    @Override
    public void delete(String url) {
        if (url == null || url.isBlank()) {
            return;
        }

        String blobName = extractBlobName(url);
        if (blobName == null || blobName.isBlank()) {
            return;
        }

        try {
            containerClient.getBlobClient(blobName).deleteIfExists();
        } catch (Exception e) {
            log.warn("Không xóa được blob {} từ Azure", blobName, e);
        }
    }

    private String extractBlobName(String url) {
        String trimmed = url.trim();
        if (trimmed.contains("/")) {
            int idx = trimmed.lastIndexOf('/');
            String name = trimmed.substring(idx + 1);
            return name.contains("?") ? name.substring(0, name.indexOf('?')) : name;
        }
        return trimmed;
    }

    private boolean looksLikeImage(byte[] h) {
        boolean jpeg = (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;
        boolean png = (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';
        boolean webp = h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';
        return jpeg || png || webp;
    }
}
