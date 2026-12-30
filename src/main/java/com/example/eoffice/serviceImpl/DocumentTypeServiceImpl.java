package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.DocumentTypeRequest;
import com.example.eoffice.dto.DocumentTypeResponse;
import com.example.eoffice.entity.DocumentType;
import com.example.eoffice.repository.DocumentTypeRepository;
import com.example.eoffice.repository.IncomingDocumentRepository;
import com.example.eoffice.repository.InternalDocumentRepository;
import com.example.eoffice.repository.OutgoingDocumentRepository;
import com.example.eoffice.service.DocumentTypeService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DocumentTypeServiceImpl implements DocumentTypeService {

    private final DocumentTypeRepository repository;
    private final IncomingDocumentRepository incomingRepository;
    private final OutgoingDocumentRepository outgoingRepository;
    private final InternalDocumentRepository internalRepository;

    @Override
    @Cacheable("documentTypes")
    public List<DocumentTypeResponse> findAll() {
        List<DocumentType> types = repository.findAllByOrderByIdAsc();

        List<DocumentTypeResponse> result = new ArrayList<>();
        for (DocumentType type : types) {
            result.add(toResponse(type));
        }
        return result;
    }
    @Override
    @Transactional
    @CacheEvict(value = "documentTypes", allEntries = true)
    public DocumentTypeResponse create(DocumentTypeRequest req) {
        DocumentType type = new DocumentType();
        copyFromRequest(type, req);
        return toResponse(repository.save(type));
    }

    @Override
    @Transactional
    @CacheEvict(value = "documentTypes", allEntries = true)
    public DocumentTypeResponse update(Long id, DocumentTypeRequest req) {
        DocumentType type = findOrThrow(id);
        copyFromRequest(type, req);
        return toResponse(repository.save(type));
    }

    @Override
    @Transactional
    @CacheEvict(value = "documentTypes", allEntries = true)
    public void delete(Long id) {
        DocumentType type = findOrThrow(id);
        boolean inUse = incomingRepository.existsByDocumentTypeIdAndDeletedFalse(id)
                || outgoingRepository.existsByDocumentTypeIdAndDeletedFalse(id)
                || internalRepository.existsByDocumentTypeIdAndDeletedFalse(id);
        if (inUse) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không thể xóa: loại văn bản này đã có văn bản sử dụng");
        }
        try {
            repository.delete(type);
            repository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không thể xóa: loại văn bản đang được sử dụng ở nơi khác");
        }
    }

    private void copyFromRequest(DocumentType type, DocumentTypeRequest req) {
        type.setName(req.getName().trim());
        String abbreviation = req.getAbbreviation();
        type.setAbbreviation(abbreviation == null || abbreviation.isBlank() ? null : abbreviation.trim());
        type.setCategory(req.getCategory().trim());
    }

    private DocumentType findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy loại văn bản"));
    }

    private DocumentTypeResponse toResponse(DocumentType type) {
        return new DocumentTypeResponse(type.getId(), type.getName(), type.getAbbreviation(), type.getCategory());
    }
}
