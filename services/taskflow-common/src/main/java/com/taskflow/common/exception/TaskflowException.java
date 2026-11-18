package com.taskflow.common.exception;

import org.springframework.http.HttpStatus;

public abstract class TaskflowException extends RuntimeException {

    private final HttpStatus status;

    protected TaskflowException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    protected TaskflowException(HttpStatus status, String message, Throwable cause) {
        super(message, cause);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
