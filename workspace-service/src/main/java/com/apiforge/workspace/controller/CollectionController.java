package com.apiforge.workspace.controller;

import com.apiforge.workspace.dto.Dtos.CollectionInput;
import com.apiforge.workspace.dto.Dtos.CollectionView;
import com.apiforge.workspace.dto.Dtos.RequestInput;
import com.apiforge.workspace.dto.Dtos.RequestView;
import com.apiforge.workspace.service.CollectionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/collections")
@Tag(name = "Collections", description = "Collections and their saved requests")
public class CollectionController {

    private final CollectionService service;

    public CollectionController(CollectionService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List collections")
    public List<CollectionView> list() {
        return service.list();
    }

    @PostMapping
    @Operation(summary = "Create a collection (201, 400, 409)")
    public ResponseEntity<CollectionView> create(@Valid @RequestBody CollectionInput input) {
        CollectionView created = service.create(input);
        return ResponseEntity.created(URI.create("/api/v1/collections/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a collection (200, 404)")
    public CollectionView get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a collection (200, 400, 404, 409)")
    public CollectionView update(@PathVariable UUID id, @Valid @RequestBody CollectionInput input) {
        return service.update(id, input);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a collection and its requests (204, 404)")
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }

    // ----- saved requests -----

    @GetMapping("/{id}/requests")
    @Operation(summary = "List the requests of a collection (200, 404)")
    public List<RequestView> listRequests(@PathVariable UUID id) {
        return service.listRequests(id);
    }

    @PostMapping("/{id}/requests")
    @Operation(summary = "Add a request to a collection (201, 400, 404)")
    public ResponseEntity<RequestView> addRequest(@PathVariable UUID id, @Valid @RequestBody RequestInput input) {
        RequestView created = service.addRequest(id, input);
        return ResponseEntity.created(URI.create("/api/v1/collections/" + id + "/requests/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}/requests/{rid}")
    @Operation(summary = "Update a request (200, 400, 404)")
    public RequestView updateRequest(@PathVariable UUID id, @PathVariable UUID rid,
                                     @Valid @RequestBody RequestInput input) {
        return service.updateRequest(id, rid, input);
    }

    @DeleteMapping("/{id}/requests/{rid}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a request (204, 404)")
    public void deleteRequest(@PathVariable UUID id, @PathVariable UUID rid) {
        service.deleteRequest(id, rid);
    }
}
