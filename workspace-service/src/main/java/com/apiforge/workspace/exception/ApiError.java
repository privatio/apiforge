package com.apiforge.workspace.exception;

import java.time.Instant;
import java.util.List;

/** Uniform error body returned by every error response. */
public record ApiError(Instant timestamp, int status, String error, String message, String path,
                       List<String> details) {
}
