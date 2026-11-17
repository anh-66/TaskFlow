package com.taskflow.organization.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ResourceConflictException extends TaskflowException {
    public ResourceConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
