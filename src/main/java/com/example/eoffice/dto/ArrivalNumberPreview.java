package com.example.eoffice.dto;

import java.util.List;

/** Số đến gợi ý và các số còn thiếu trong sổ của năm (chỉ để cảnh báo, không cấp lại). */
public record ArrivalNumberPreview(long arrivalNumber, List<Long> missingNumbers, long missingCount) {
}
