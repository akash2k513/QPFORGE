package com.qpforge.repo;

import com.qpforge.model.PaperEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaperRepo extends JpaRepository<PaperEntity, Long> {
    List<PaperEntity> findByOwnerId(Long ownerId);
}
