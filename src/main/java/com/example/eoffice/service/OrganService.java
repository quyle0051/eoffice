package com.example.eoffice.service;

import com.example.eoffice.dto.OrganRequest;
import com.example.eoffice.dto.OrganResponse;

import java.util.List;

public interface OrganService {
    List<OrganResponse> findAll();

    OrganResponse findById(Long id);

    OrganResponse create(OrganRequest request);

    OrganResponse update(Long id, OrganRequest request);

    void delete(Long id);
}
