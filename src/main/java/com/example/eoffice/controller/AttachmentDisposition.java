package com.example.eoffice.controller;

import java.util.Locale;
import java.util.Set;

/** Quyết định tệp đính kèm được mở ngay trên trình duyệt hay bắt buộc tải về. */
final class AttachmentDisposition {
    /** Chỉ PDF và ảnh không chứa được mã chạy; HTML, SVG, XML... phải tải về. */
    private static final Set<String> INLINE_TYPES = Set.of(
            "application/pdf", "image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp");

    private AttachmentDisposition() {
    }

    static String header(String contentType, String encodedName) {
        boolean inline = contentType != null && INLINE_TYPES.contains(contentType.toLowerCase(Locale.ROOT));
        return (inline ? "inline" : "attachment") + "; filename*=UTF-8''" + encodedName;
    }
}
