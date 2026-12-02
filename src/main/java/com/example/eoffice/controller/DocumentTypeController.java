package com.example.eoffice.controller;


import com.example.eoffice.dto.DocumentTypeRequest;
import com.example.eoffice.dto.DocumentTypeResponse;
import com.example.eoffice.service.DocumentTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/document-types")
@RequiredArgsConstructor
public class DocumentTypeController {

    private final DocumentTypeService service;

    @GetMapping
    public List<DocumentTypeResponse> findAll() {
        return service.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentTypeResponse create(@Valid @RequestBody DocumentTypeRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id:\\d+}")
    public DocumentTypeResponse update(@PathVariable("id") Long id, @Valid @RequestBody DocumentTypeRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}
