package com.sportshop.common.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.sportshop.common.exception.CatalogException;

@Component
public class FileStorage {
    private final Path root;

    public FileStorage(@Value("${app.upload.dir:uploads}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize().resolve("products");
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String store(MultipartFile file) {
        if (file.isEmpty())
            throw CatalogException.badRequest("File ảnh rỗng");
        String ext = switch (Objects.toString(file.getContentType(), "")) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> throw CatalogException.badRequest("Chỉ chấp nhận ảnh JPG, PNG hoặc WEBP");
        };
        String name = UUID.randomUUID() + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, root.resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return "/uploads/products/" + name;
    }

    public void deleteQuietly(String url) {
        try {
            Files.deleteIfExists(root.resolve(Path.of(url).getFileName()));
        } catch (IOException ignored) {
        }
    }
}