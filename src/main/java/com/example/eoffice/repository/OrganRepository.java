package com.example.eoffice.repository;

import com.example.eoffice.entity.Organ;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrganRepository extends JpaRepository<Organ, Long> {
    List<Organ> findAllByDeletedFalseOrderByOrganNameAsc();

    Optional<Organ> findByIdAndDeletedFalse(Long id);

    boolean existsByOrganId(String organId);

    boolean existsByOrganIdAndIdNot(String organId, Long id);
}
