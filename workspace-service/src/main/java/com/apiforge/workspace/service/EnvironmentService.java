package com.apiforge.workspace.service;

import com.apiforge.workspace.domain.EnvironmentEntity;
import com.apiforge.workspace.domain.EnvironmentRepository;
import com.apiforge.workspace.dto.Dtos.EnvironmentInput;
import com.apiforge.workspace.dto.Dtos.EnvironmentView;
import com.apiforge.workspace.exception.BadRequestException;
import com.apiforge.workspace.exception.ConflictException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class EnvironmentService {

    private static final Pattern VARIABLE_NAME = Pattern.compile("[A-Za-z0-9_.-]+");

    private final EnvironmentRepository environments;

    public EnvironmentService(EnvironmentRepository environments) {
        this.environments = environments;
    }

    @Transactional(readOnly = true)
    public List<EnvironmentView> list() {
        return environments.findAllByOrderByNameAsc().stream().map(EnvironmentView::from).toList();
    }

    @Transactional
    public EnvironmentView create(EnvironmentInput in) {
        String name = in.name().trim();
        if (environments.existsByNameIgnoreCase(name)) {
            throw new ConflictException("An environment named '" + name + "' already exists");
        }
        if (in.variables() != null) {
            for (String key : in.variables().keySet()) {
                if (key == null || !VARIABLE_NAME.matcher(key).matches()) {
                    throw new BadRequestException(
                            "Invalid variable name '" + key + "' (letters, digits, '_', '.', '-' only)");
                }
            }
        }
        return EnvironmentView.from(environments.save(new EnvironmentEntity(name, in.variables())));
    }
}
