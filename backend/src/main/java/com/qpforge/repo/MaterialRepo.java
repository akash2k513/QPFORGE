package com.qpforge.repo;

import com.qpforge.model.Material;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MaterialRepo extends JpaRepository<Material, Long> {
    List<Material> findByOwnerId(Long ownerId);
    long countByOwnerId(Long ownerId);
    Optional<Material> findByIdAndOwnerId(Long id, Long ownerId);
    List<Material> findByIdInAndOwnerId(Collection<Long> ids, Long ownerId);
}
