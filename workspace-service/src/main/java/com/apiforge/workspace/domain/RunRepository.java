package com.apiforge.workspace.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface RunRepository extends JpaRepository<RunEntity, UUID> {
}
