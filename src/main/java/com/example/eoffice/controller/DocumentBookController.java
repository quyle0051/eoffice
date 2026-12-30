package com.example.eoffice.controller;

import com.example.eoffice.dto.DocumentBookRequest;
import com.example.eoffice.dto.DocumentBookResponse;
import com.example.eoffice.serviceImpl.DocumentBookServiceImpl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/document-books")
@RequiredArgsConstructor
public class DocumentBookController {

    private final DocumentBookServiceImpl  service;

    @GetMapping
    public List<DocumentBookResponse> findAll(@RequestParam(name = "type", required = false) String type) {
        return service.findAll(type);
    }

    @GetMapping("/{id}")
    public DocumentBookResponse findById(@PathVariable("id") Long id) {
        return service.findById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentBookResponse create(@Valid @RequestBody DocumentBookRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public DocumentBookResponse update(@PathVariable("id") Long id, @Valid @RequestBody DocumentBookRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") Long id) {
        service.delete(id);
    }
}
