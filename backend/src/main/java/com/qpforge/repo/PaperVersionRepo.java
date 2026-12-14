package com.qpforge.repo;

import com.qpforge.model.PaperVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PaperVersionRepo extends JpaRepository<PaperVersion, Long> {
    List<PaperVersion> findByPaperIdOrderByNumberDesc(Long paperId);
    java.util.Optional<PaperVersion> findByPaperIdAndNumber(Long paperId, int number);
}
