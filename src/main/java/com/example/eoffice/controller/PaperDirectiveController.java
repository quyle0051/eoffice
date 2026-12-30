package com.example.eoffice.controller;

import com.example.eoffice.entity.PaperDirective;
import com.example.eoffice.repository.PaperDirectiveRepository;
import com.example.eoffice.repository.PaperDirectiveRepository.Summary;
import com.example.eoffice.service.IncomingDocumentService;
import com.example.eoffice.serviceImpl.DocumentJournal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/incoming-documents/{documentId}/paper-directives")
public class PaperDirectiveController {
    private final IncomingDocumentService incoming;
    private final PaperDirectiveRepository records;
    private final DocumentJournal journal;

    @GetMapping
    public List<Summary> list(@PathVariable Long documentId) {
        incoming.findById(documentId);
        return records.findByDocumentIdOrderByIdDesc(documentId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional(rollbackFor = IOException.class)
    public Summary save(@PathVariable Long documentId, @RequestParam MultipartFile file,
                        @RequestParam String note, Principal user) throws IOException {
        incoming.findById(documentId);
        note = note.strip();
        if (note.isBlank() || note.length() > 5000) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Bút phê phải có từ 1 đến 5.000 ký tự");
        }
        // Spring applies the same multipart file limit as document registration.
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tệp trống");
        }
        byte[] data = file.getBytes();
        String type = detectType(data);
        String name = file.getOriginalFilename();
        if (name == null || name.isBlank() || name.length() > 240 || name.matches("(?s).*[\\p{Cntrl}/\\\\].*")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tên tệp không hợp lệ");
        }
        var entry = new PaperDirective();
        entry.setDocumentId(documentId);
        entry.setRecordedBy(user.getName());
        entry.setRecordedAt(LocalDateTime.now());
        entry.setFileName(name);
        entry.setMediaType(type);
        entry.setNote(note);
        entry.setContent(data);
        records.save(entry);
        journal.record(new DocumentJournal.Entry("incoming", documentId, "PAPER_DIRECTIVE", null, null, name));
        return new Summary(entry.getId(), name, user.getName(), entry.getRecordedAt(), note);
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> download(@PathVariable Long documentId, @PathVariable Long id) {
        incoming.findById(documentId);
        PaperDirective entry = records.findByIdAndDocumentId(id, documentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var disposition = ContentDisposition.attachment()
                .filename(entry.getFileName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.parseMediaType(entry.getMediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString()).body(entry.getContent());
    }

    private String detectType(byte[] data) {
        if (data.length >= 8) {
            if (Arrays.equals(Arrays.copyOf(data, 5), "%PDF-".getBytes(StandardCharsets.US_ASCII))) {
                return MediaType.APPLICATION_PDF_VALUE;
            }
            if (Arrays.equals(Arrays.copyOf(data, 8), new byte[]{-119, 80, 78, 71, 13, 10, 26, 10})) {
                return MediaType.IMAGE_PNG_VALUE;
            }
            if (data[0] == -1 && data[1] == -40 && data[2] == -1) {
                return MediaType.IMAGE_JPEG_VALUE;
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ nhận tệp PDF, PNG hoặc JPEG");
    }
}
