package com.atlasrh.exception;

import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;

public record SecurityError(LocalDateTime timestamp, int status, String message) {
    public SecurityError(HttpStatus status, String message) {
        this(LocalDateTime.now(), status.value(), message);
    }
}
