package com.qpforge.repo;

import com.qpforge.model.BankQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BankRepo extends JpaRepository<BankQuestion, Long> {
    List<BankQuestion> findByOwnerId(Long ownerId);
    long countByOwnerId(Long ownerId);
    Optional<BankQuestion> findByIdAndOwnerId(Long id, Long ownerId);
}
