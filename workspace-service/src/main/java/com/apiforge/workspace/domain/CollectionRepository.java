package com.apiforge.workspace.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CollectionRepository extends JpaRepository<CollectionEntity, UUID> {
    List<CollectionEntity> findAllByOrderByCreatedAtAsc();

    boolean existsByNameIgnoreCase(String name);

    Optional<CollectionEntity> findByNameIgnoreCase(String name);
}
