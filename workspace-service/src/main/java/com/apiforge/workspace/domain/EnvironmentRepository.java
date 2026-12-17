package com.apiforge.workspace.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EnvironmentRepository extends JpaRepository<EnvironmentEntity, UUID> {
    List<EnvironmentEntity> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);
}
