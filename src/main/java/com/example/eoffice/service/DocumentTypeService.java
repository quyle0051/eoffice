package com.example.eoffice.service;

import com.example.eoffice.dto.DocumentTypeRequest;
import com.example.eoffice.dto.DocumentTypeResponse;

import java.util.List;

public interface DocumentTypeService {
    List<DocumentTypeResponse> findAll();

    DocumentTypeResponse create(DocumentTypeRequest request);

    DocumentTypeResponse update(Long id, DocumentTypeRequest request);

    void delete(Long id);
}
