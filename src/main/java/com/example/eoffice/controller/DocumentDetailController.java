package com.example.eoffice.controller;

import com.example.eoffice.serviceImpl.DocumentDetailService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class DocumentDetailController {
    private final DocumentDetailService service;

    @GetMapping("/api/{kind:incoming|internal|outgoing}-documents/{id}/detail-view")
    public DocumentDetailService.Detail refresh(@PathVariable("kind") String kind, @PathVariable("id") Long id) {
        return service.load(kind, id, false);
    }

    @PostMapping("/api/{kind:incoming|internal|outgoing}-documents/{id}/detail-view")
    public DocumentDetailService.Detail open(@PathVariable("kind") String kind, @PathVariable("id") Long id) {
        return service.load(kind, id, true);
    }
}
