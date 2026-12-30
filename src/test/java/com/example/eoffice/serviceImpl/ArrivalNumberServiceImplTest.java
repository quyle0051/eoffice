package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.ArrivalNumberPreview;
import com.example.eoffice.entity.DocumentBook;
import com.example.eoffice.entity.DocumentBookType;
import com.example.eoffice.repository.DocumentBookRepository;
import com.example.eoffice.repository.IncomingDocumentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArrivalNumberServiceImplTest {
    @Mock IncomingDocumentRepository repository;
    @Mock DocumentBookRepository bookRepository;
    @InjectMocks IncomingDocumentServiceImpl service;

    private ArrivalNumberPreview preview(List<Long> used) {
        DocumentBookType type = new DocumentBookType();
        type.setCode("INCOMING");
        DocumentBook book = new DocumentBook();
        book.setId(1L);
        book.setBookType(type);
        when(bookRepository.findByIdAndDeletedFalse(1L)).thenReturn(Optional.of(book));
        when(repository.findReservedArrivalNumbers(1L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(used);
        return service.previewArrivalNumber(1L, LocalDate.of(2026, 12, 14));
    }

    @Test void suggestsNextNumberAndReportsGap() {
        ArrivalNumberPreview result = preview(List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 9L));
        assertEquals(10L, result.arrivalNumber());
        assertEquals(List.of(8L), result.missingNumbers());
        assertEquals(1L, result.missingCount());
    }

    @Test void startsAtOneInEmptyBook() {
        ArrivalNumberPreview result = preview(List.of());
        assertEquals(1L, result.arrivalNumber());
        assertEquals(0L, result.missingCount());
    }

    @Test void limitsListedGapsButCountsAll() {
        ArrivalNumberPreview result = preview(List.of(100L));
        assertEquals(101L, result.arrivalNumber());
        assertEquals(20, result.missingNumbers().size());
        assertEquals(99L, result.missingCount());
    }
}
