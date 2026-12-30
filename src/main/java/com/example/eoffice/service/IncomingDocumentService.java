package com.example.eoffice.service;

import com.example.eoffice.dto.ArrivalNumberPreview;

import com.example.eoffice.dto.IncomingDocumentRequest;
import com.example.eoffice.dto.IncomingDocumentResponse;
import com.example.eoffice.dto.IncomingSearchRequest;
import com.example.eoffice.dto.PageResponse;

import java.time.LocalDate;

public interface IncomingDocumentService {
    ArrivalNumberPreview previewArrivalNumber(Long documentBookId, LocalDate arrivalDate);

    PageResponse<IncomingDocumentResponse> search(IncomingSearchRequest request);

    IncomingDocumentResponse findById(Long id);

    IncomingDocumentResponse create(IncomingDocumentRequest request);

    IncomingDocumentResponse update(Long id, IncomingDocumentRequest request);

    void delete(Long id);
}
