package com.apiforge.workspace.controller;

import com.apiforge.workspace.dto.Dtos.EnvironmentInput;
import com.apiforge.workspace.dto.Dtos.EnvironmentView;
import com.apiforge.workspace.service.EnvironmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/v1/environments")
@Tag(name = "Environments", description = "Sets of variables such as {{baseUrl}}")
public class EnvironmentController {

    private final EnvironmentService service;

    public EnvironmentController(EnvironmentService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List environments")
    public List<EnvironmentView> list() {
        return service.list();
    }

    @PostMapping
    @Operation(summary = "Create an environment (201, 400, 409)")
    public ResponseEntity<EnvironmentView> create(@Valid @RequestBody EnvironmentInput input) {
        EnvironmentView created = service.create(input);
        return ResponseEntity.created(URI.create("/api/v1/environments/" + created.id())).body(created);
    }
}
