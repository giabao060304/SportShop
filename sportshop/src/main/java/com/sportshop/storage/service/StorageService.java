package com.sportshop.storage.service;

import org.springframework.web.multipart.MultipartFile;

/** Dùng interface để sau này đổi sang Cloudinary/S3 mà không sửa nơi gọi. */
public interface StorageService {

    /** Lưu file, trả về đường dẫn công khai (vd /uploads/abc.jpg). */
    String save(MultipartFile file);

    void delete(String url);
}