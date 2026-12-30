package com.example.eoffice.serviceImpl;


import java.util.ArrayList;
import com.example.eoffice.dto.ArrivalNumberPreview;
import com.example.eoffice.dto.IncomingDocumentRequest;
import com.example.eoffice.dto.IncomingDocumentResponse;
import com.example.eoffice.dto.IncomingSearchRequest;
import com.example.eoffice.dto.PageResponse;
import com.example.eoffice.entity.DocumentBook;
import com.example.eoffice.entity.DocumentType;
import com.example.eoffice.entity.IncomingDocument;
import com.example.eoffice.entity.IncomingDocumentStatus;
import com.example.eoffice.repository.DocumentBookRepository;
import com.example.eoffice.repository.DocumentTypeRepository;
import com.example.eoffice.repository.IncomingDocumentRepository;
import com.example.eoffice.repository.TaskRepository;
import com.example.eoffice.search.IncomingDocumentChangedEvent;
import com.example.eoffice.search.IncomingSearchService;
import com.example.eoffice.service.IncomingDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IncomingDocumentServiceImpl implements IncomingDocumentService {

    private static final int MAX_MISSING_SHOWN = 20;

    private static final String DEFAULT_LANGUAGE = "Tiếng Việt";

    private final IncomingDocumentRepository repository;
    private final ReplyDocuments replyDocuments;
    private final DocumentBookRepository bookRepository;
    private final DocumentTypeRepository typeRepository;
    private final TaskRepository taskRepository;
    private final ApplicationEventPublisher publisher;
    private final IncomingSearchService searchService;


    @Override
    @Transactional(readOnly = true)
    public PageResponse<IncomingDocumentResponse> search(IncomingSearchRequest req) {
        String viewerEmail = ReplyDocuments.resolveRestrictedViewerEmail();
        try {
            // Ưu tiên Elasticsearch: tìm toàn văn, bỏ dấu tiếng Việt, xếp theo độ liên quan
            IncomingSearchService.IdPage found = searchService.search(req, viewerEmail);
            Map<Long, IncomingDocument> byId = repository.findAllByIdInAndDeletedFalse(found.ids()).stream()
                    .collect(Collectors.toMap(IncomingDocument::getId, d -> d));
            List<IncomingDocumentResponse> content = found.ids().stream()
                    .map(byId::get)
                    .filter(Objects::nonNull)
                    .map(this::toResponse)
                    .toList();
            int size = Math.min(Math.max(req.getSize(), 1), 100);
            int totalPages = (int) Math.ceil(found.total() / (double) size);
            return new PageResponse<>(content, Math.max(req.getPage(), 0), size, found.total(), totalPages);
        } catch (Exception e) {
            // Elasticsearch không dùng được thì quay về tìm kiếm cơ bản bằng MySQL
            log.warn("Elasticsearch lỗi, chuyển sang tìm kiếm MySQL: {}", e.getMessage());
            return searchInMySql(req, viewerEmail);
        }
    }

    /** Phương án dự phòng: chỉ hỗ trợ từ khóa, sổ, loại và khoảng ngày đến. */
    public PageResponse<IncomingDocumentResponse> searchInMySql(IncomingSearchRequest req, String viewerEmail) {
        int safePage = Math.max(req.getPage(), 0);
        int safeSize = (req.getSize() <= 0) ? 10 : Math.min(req.getSize(), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        String searchPattern = null;
        String cleaned = cleanText(req.getKeyword());
        if (cleaned != null) {
            searchPattern = "%" + cleaned.toLowerCase() + "%";
        }


        Page<IncomingDocument> docPage = repository.search(
                searchPattern,
                req.getDocumentBookId(),
                req.getDocumentTypeId(),
                req.getArrivalFrom(),
                req.getArrivalTo(),
                viewerEmail,
                pageable
        );

        List<IncomingDocumentResponse> content = docPage.getContent()
                .stream()
                .map(this::toResponse)
                .toList();

        return new PageResponse<>(
                content,
                docPage.getNumber(),
                docPage.getSize(),
                docPage.getTotalElements(),
                docPage.getTotalPages()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public IncomingDocumentResponse findById(Long id) {
        IncomingDocument document = findDocOrThrow(id);
        String viewerEmail = ReplyDocuments.resolveRestrictedViewerEmail();
        if (viewerEmail != null && !canUserViewDocument(document, viewerEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem văn bản này");
        }
        return toResponse(document);
    }

    private boolean canUserViewDocument(IncomingDocument doc, String email) {
        if (doc.getCurrentHandler() != null && email.equalsIgnoreCase(doc.getCurrentHandler().getEmail())) {
            return true;
        }
        return doc.getParticipants() != null && doc.getParticipants().stream()
                .anyMatch(u -> email.equalsIgnoreCase(u.getEmail()));
    }

    @Override
    @Transactional(readOnly = true)
    public ArrivalNumberPreview previewArrivalNumber(Long documentBookId, LocalDate arrivalDate) {
        if (arrivalDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn ngày đến");
        }
        DocumentBook book = bookRepository.findByIdAndDeletedFalse(documentBookId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sổ văn bản không tồn tại hoặc đã bị xóa"));
        if (book.getBookType() == null || !"INCOMING".equals(book.getBookType().getCode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vui lòng chọn sổ văn bản đến");
        }
        // Preview only; create() still locks the book and allocates the final number.
        return arrivalNumberPreview(book.getId(), arrivalDate);
    }

    @Override
    @Transactional
    public IncomingDocumentResponse create(IncomingDocumentRequest request) {
        DocumentBook book = findBookForUpdateOrThrow(request.getDocumentBookId());
        DocumentType type = findTypeOrThrow(request.getDocumentTypeId());

        IncomingDocument doc = new IncomingDocument();
        doc.setDocumentBook(book);
        doc.setDocumentType(type);
        copyFromRequest(doc, request);
        checkDates(doc);

        Long number = request.getArrivalNumber();
        ArrivalNumberPreview preview = arrivalNumberPreview(book.getId(), doc.getArrivalDate());
        if (number == null) {
            number = preview.arrivalNumber();
        }
        if (number <= 0 || number > 9007199254740991L) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Số đến phải là số nguyên dương trong phạm vi cho phép");
        }
        int year = doc.getArrivalDate().getYear();
        if (repository.existsByDocumentBookIdAndArrivalNumberAndArrivalDateBetween(
                book.getId(), number, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Số đến " + number + " đã tồn tại trong sổ văn bản năm " + year + ". Vui lòng nhập số khác.");
        }
        if (number < preview.arrivalNumber()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Không cấp bù số đến " + number + ". Số đến tiếp theo là " + preview.arrivalNumber() + ".");
        }
        doc.setArrivalNumber(number);

        IncomingDocument saved = repository.save(doc);
        publisher.publishEvent(new DocumentJournal.Entry("incoming", saved.getId(), "REGISTERED", null, null, null));
        publisher.publishEvent(new IncomingDocumentChangedEvent(saved.getId()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public IncomingDocumentResponse update(Long id, IncomingDocumentRequest request) {
        IncomingDocument doc = findDocOrThrow(id);

        if (request.getArrivalNumber() != null && !request.getArrivalNumber().equals(doc.getArrivalNumber())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không được đổi số đến của văn bản đã đăng ký");
        }

        DocumentBook oldBook = doc.getDocumentBook();
        if (oldBook != null && !oldBook.getId().equals(request.getDocumentBookId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không được đổi sổ văn bản của văn bản đã đăng ký");
        }

        LocalDate oldArrivalDate = doc.getArrivalDate();
        LocalDate newArrivalDate = request.getArrivalDate();
        if (newArrivalDate != null && oldArrivalDate != null
                && newArrivalDate.getYear() != oldArrivalDate.getYear()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Không được đổi ngày đến sang năm khác");
        }

        doc.setDocumentType(findTypeOrThrow(request.getDocumentTypeId()));
        copyFromRequest(doc, request);
        checkDates(doc);

        IncomingDocument saved = repository.save(doc);
        publisher.publishEvent(new IncomingDocumentChangedEvent(saved.getId()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        IncomingDocument doc = findDocOrThrow(id);
        if (doc.getStatus() != IncomingDocumentStatus.NEW || taskRepository.existsByIncomingDocumentId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Văn bản đã được trình hoặc phân phối, không thể xóa");
        }
        doc.setDeleted(true);
        repository.save(doc);
        publisher.publishEvent(new IncomingDocumentChangedEvent(doc.getId()));
    }

    private IncomingDocument findDocOrThrow(Long id) {
        Optional<IncomingDocument> found = repository.findByIdAndDeletedFalse(id);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy văn bản đến");
        }
        return found.get();
    }

    private IncomingDocumentResponse toResponse(IncomingDocument incomingDocument) {
        Long bookId = null;
        String bookName = null;
        if (incomingDocument.getDocumentBook() != null) {
            bookId = incomingDocument.getDocumentBook().getId();
            bookName = incomingDocument.getDocumentBook().getName();
        }

        Long typeId = null;
        String typeName = null;
        String typeAbbreviation = null;
        if (incomingDocument.getDocumentType() != null) {
            typeId = incomingDocument.getDocumentType().getId();
            typeName = incomingDocument.getDocumentType().getName();
            typeAbbreviation = incomingDocument.getDocumentType().getAbbreviation();
        }

        Long handlerId = null;
        String handlerEmail = null;
        String handlerName = null;
        if (incomingDocument.getCurrentHandler() != null) {
            handlerId = incomingDocument.getCurrentHandler().getId();
            handlerEmail = incomingDocument.getCurrentHandler().getEmail();
            handlerName = incomingDocument.getCurrentHandler().getFullName();
        }

        return IncomingDocumentResponse.builder()
                .id(incomingDocument.getId())
                .documentBookId(bookId)
                .documentBookName(bookName)
                .documentTypeId(typeId)
                .documentTypeName(typeName)
                .documentTypeAbbreviation(typeAbbreviation)
                .arrivalNumber(incomingDocument.getArrivalNumber())
                .arrivalDate(incomingDocument.getArrivalDate())
                .codeNumber(incomingDocument.getCodeNumber())
                .codeNotation(incomingDocument.getCodeNotation())
                .issuedDate(incomingDocument.getIssuedDate())
                .organName(incomingDocument.getOrganName())
                .replyTo(incomingDocument.getReplyTo())
                .subject(incomingDocument.getSubject())
                .language(incomingDocument.getLanguage())
                .pageAmount(incomingDocument.getPageAmount())
                .docOrdinal(incomingDocument.getDocOrdinal())
                .description(incomingDocument.getDescription())
                .signerPosition(incomingDocument.getSignerPosition())
                .signerFullName(incomingDocument.getSignerFullName())
                .priority(incomingDocument.getPriority())
                .toPlaces(incomingDocument.getToPlaces())
                .traceHeaderList(incomingDocument.getTraceHeaderList())
                .dueDate(incomingDocument.getDueDate())
                .status(incomingDocument.getStatus() != null ? incomingDocument.getStatus().name() : "NEW")
                .attachmentName(incomingDocument.getAttachmentName())
                .currentHandlerId(handlerId)
                .currentHandlerEmail(handlerEmail)
                .currentHandlerName(handlerName)
                .build();
    }

    private DocumentBook findBookForUpdateOrThrow(Long bookId) {
        Optional<DocumentBook> found = bookRepository.findActiveByIdForUpdate(bookId);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Sổ văn bản không tồn tại hoặc đã bị xóa");
        }
        return found.get();
    }

    private DocumentType findTypeOrThrow(Long typeId) {
        Optional<DocumentType> found = typeRepository.findById(typeId);
        if (found.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại văn bản không tồn tại");
        }
        return found.get();
    }


    private void copyFromRequest(IncomingDocument doc, IncomingDocumentRequest request) {
        if (request.getReplyTo() != null && !request.getReplyTo().equals(doc.getReplyTo())) {
            replyDocuments.validate(request.getReplyTo(), "incoming", doc.getId());
        }
        doc.setReplyTo(request.getReplyTo());
        doc.setSubject(request.getSubject().trim());
        doc.setCodeNumber(cleanText(request.getCodeNumber()));
        doc.setCodeNotation(cleanText(request.getCodeNotation()));
        doc.setIssuedDate(request.getIssuedDate());
        doc.setOrganName(cleanText(request.getOrganName()));
        doc.setPageAmount(request.getPageAmount());
        doc.setDocOrdinal(request.getDocOrdinal());
        doc.setDescription(cleanText(request.getDescription()));
        doc.setSignerPosition(cleanText(request.getSignerPosition()));
        doc.setSignerFullName(cleanText(request.getSignerFullName()));
        doc.setPriority(request.getPriority());
        doc.setToPlaces(cleanText(request.getToPlaces()));
        doc.setTraceHeaderList(request.getTraceHeaderList());
        doc.setDueDate(request.getDueDate());

        String language = cleanText(request.getLanguage());
        if (language == null) {
            doc.setLanguage(DEFAULT_LANGUAGE);
        } else {
            doc.setLanguage(language);
        }

        if (request.getArrivalDate() != null) {
            doc.setArrivalDate(request.getArrivalDate());
        } else if (doc.getArrivalDate() == null) {
            doc.setArrivalDate(LocalDate.now());
        }
    }

    private void checkDates(IncomingDocument doc) {
        LocalDate arrival = doc.getArrivalDate();

        if (doc.getIssuedDate() != null && doc.getIssuedDate().isAfter(arrival)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ngày ban hành không được sau ngày đến");
        }
        if (doc.getDueDate() != null && doc.getDueDate().isBefore(arrival)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Hạn giải quyết không được trước ngày đến");
        }
    }

    /** Số tiếp theo là số lớn nhất đã cấp cộng một, giữ đúng trình tự tiếp nhận (Điều 22 NĐ 30/2020/NĐ-CP). */
    private ArrivalNumberPreview arrivalNumberPreview(Long bookId, LocalDate arrivalDate) {
        LocalDate startOfYear = LocalDate.of(arrivalDate.getYear(), 1, 1);
        LocalDate endOfYear = LocalDate.of(arrivalDate.getYear(), 12, 31);

        List<Long> missing = new ArrayList<>();
        long missingCount = 0;
        long next = 1L;
        // Danh sách tăng dần, gồm cả số của hồ sơ đã xóa mềm.
        for (long reserved : repository.findReservedArrivalNumbers(bookId, startOfYear, endOfYear)) {
            missingCount += reserved - next;
            for (long n = next; n < reserved && missing.size() < MAX_MISSING_SHOWN; n++) {
                missing.add(n);
            }
            next = reserved + 1;
        }
        return new ArrivalNumberPreview(next, missing, missingCount);
    }

    private String cleanText(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }
}
