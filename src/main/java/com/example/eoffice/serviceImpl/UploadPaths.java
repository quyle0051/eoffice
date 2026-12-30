package com.example.eoffice.serviceImpl;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Path;

/** Chặn tên tệp tải lên làm đường dẫn lưu vượt ra ngoài thư mục đính kèm. */
public final class UploadPaths {
    private UploadPaths() {
    }

    public static String safeName(String originalName, String fallback) {
        if (originalName == null || originalName.isBlank()) {
            return fallback;
        }
        return originalName.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
    }

    public static Path resolve(Path directory, String storedName) {
        Path base = directory.normalize();
        Path target = base.resolve(storedName).normalize();
        if (!target.startsWith(base)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tên tệp không hợp lệ");
        }
        return target;
    }
}
