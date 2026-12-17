package com.apiforge.workspace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "saved_requests")
public class SavedRequestEntity {

    @Id
    private UUID id;

    @Column(name = "collection_id", nullable = false)
    private UUID collectionId;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 10)
    private RequestType type;

    @Column(nullable = false, length = 10)
    private String method;

    @Column(nullable = false, length = 2000)
    private String url;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> headers = new LinkedHashMap<>();

    @Column(columnDefinition = "TEXT")
    private String body;

    @Column(name = "soap_action", length = 500)
    private String soapAction;

    @Column(name = "timeout_ms")
    private Integer timeoutMs;

    @Column(nullable = false)
    private int position;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected SavedRequestEntity() {
    }

    public SavedRequestEntity(UUID collectionId, int position) {
        this.id = UUID.randomUUID();
        this.collectionId = collectionId;
        this.position = position;
        this.createdAt = LocalDateTime.now();
    }

    public void apply(String name, RequestType type, String method, String url, Map<String, String> headers,
                      String body, String soapAction, Integer timeoutMs) {
        this.name = name;
        this.type = type;
        this.method = (method == null || method.isBlank())
                ? (type == RequestType.SOAP ? "POST" : "GET")
                : method.toUpperCase(Locale.ROOT);
        this.url = url;
        this.headers = headers == null ? new LinkedHashMap<>() : new LinkedHashMap<>(headers);
        this.body = body;
        this.soapAction = soapAction;
        this.timeoutMs = timeoutMs == null ? 0 : timeoutMs;
    }

    public UUID getId() { return id; }
    public UUID getCollectionId() { return collectionId; }
    public String getName() { return name; }
    public RequestType getType() { return type; }
    public String getMethod() { return method; }
    public String getUrl() { return url; }
    public Map<String, String> getHeaders() { return headers; }
    public String getBody() { return body; }
    public String getSoapAction() { return soapAction; }
    public Integer getTimeoutMs() { return timeoutMs; }
    public int getPosition() { return position; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
