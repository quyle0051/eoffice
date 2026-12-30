package com.example.eoffice.serviceImpl;

import com.example.eoffice.dto.OrganRequest;
import com.example.eoffice.dto.OrganResponse;
import com.example.eoffice.entity.Organ;
import com.example.eoffice.repository.OrganRepository;
import com.example.eoffice.service.OrganService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrganServiceImpl implements OrganService {

    private final OrganRepository organRepository;

    @Override
    @Transactional(readOnly = true)
    public List<OrganResponse> findAll() {
        return organRepository.findAllByDeletedFalseOrderByOrganNameAsc().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OrganResponse findById(Long id) {
        return toResponse(findOrThrow(id));
    }

    @Override
    @Transactional
    public OrganResponse create(OrganRequest req) {
        String organId = req.getOrganId().trim();
        if (organRepository.existsByOrganId(organId)) {
            throw badRequest("Mã định danh \"" + organId + "\" đã tồn tại");
        }
        Organ organ = new Organ();
        copyFromRequest(organ, req);
        return toResponse(organRepository.save(organ));
    }

    @Override
    @Transactional
    public OrganResponse update(Long id, OrganRequest req) {
        Organ organ = findOrThrow(id);
        String organId = req.getOrganId().trim();
        if (organRepository.existsByOrganIdAndIdNot(organId, id)) {
            throw badRequest("Mã định danh \"" + organId + "\" đã tồn tại");
        }
        copyFromRequest(organ, req);
        return toResponse(organRepository.save(organ));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        Organ organ = findOrThrow(id);
        organ.setDeleted(true);
        organRepository.save(organ);
    }

    private void copyFromRequest(Organ organ, OrganRequest req) {
        organ.setOrganId(req.getOrganId().trim());
        organ.setOrganName(req.getOrganName().trim());
        organ.setAddress(blankToNull(req.getAddress()));
        organ.setEmail(blankToNull(req.getEmail()));
        organ.setPhone(blankToNull(req.getPhone()));
    }

    private Organ findOrThrow(Long id) {
        return organRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy cơ quan, tổ chức"));
    }

    private OrganResponse toResponse(Organ o) {
        return new OrganResponse(o.getId(), o.getOrganId(), o.getOrganName(), o.getAddress(), o.getEmail(),
                o.getPhone());
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
