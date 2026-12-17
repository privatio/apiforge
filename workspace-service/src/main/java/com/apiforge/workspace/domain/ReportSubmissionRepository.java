package com.apiforge.workspace.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface ReportSubmissionRepository extends JpaRepository<ReportSubmissionEntity, String> {
    List<ReportSubmissionEntity> findByStatusAndNextAttemptAtBefore(String status, LocalDateTime time);

    List<ReportSubmissionEntity> findAllByOrderByCreatedAtDesc();
}
