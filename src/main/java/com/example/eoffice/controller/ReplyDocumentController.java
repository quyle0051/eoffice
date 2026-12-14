package com.example.eoffice.controller;

import com.example.eoffice.serviceImpl.ReplyDocuments;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ReplyDocumentController {
    private final ReplyDocuments documents;

    @GetMapping("/api/reply-documents")
    public List<ReplyDocuments.Option> search(@RequestParam String kind,
            @RequestParam(required = false) Long id,
            @RequestParam(required = false) Long excludeId,
            @RequestParam(defaultValue = "") String code,
            @RequestParam(defaultValue = "") String subject,
            @RequestParam(defaultValue = "0") int page) {
        return documents.find(kind, id, excludeId, code, subject, page);
    }
}
