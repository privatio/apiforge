package com.apiforge.workspace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "environments")
public class EnvironmentEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> variables = new LinkedHashMap<>();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected EnvironmentEntity() {
    }

    public EnvironmentEntity(String name, Map<String, String> variables) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.variables = variables == null ? new LinkedHashMap<>() : new LinkedHashMap<>(variables);
        this.createdAt = LocalDateTime.now();
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public Map<String, String> getVariables() { return variables; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
