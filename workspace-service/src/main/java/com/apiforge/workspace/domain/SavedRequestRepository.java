package com.apiforge.workspace.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SavedRequestRepository extends JpaRepository<SavedRequestEntity, UUID> {
    List<SavedRequestEntity> findByCollectionIdOrderByPositionAsc(UUID collectionId);

    Optional<SavedRequestEntity> findByIdAndCollectionId(UUID id, UUID collectionId);

    @Query("select coalesce(max(r.position), 0) from SavedRequestEntity r where r.collectionId = :collectionId")
    int maxPosition(@Param("collectionId") UUID collectionId);
}
