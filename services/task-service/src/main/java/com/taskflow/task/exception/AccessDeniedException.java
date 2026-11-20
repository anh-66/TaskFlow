package com.taskflow.task.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

/**
 * Truy cap tu choi (403 Forbidden).
 */
public class AccessDeniedException extends TaskflowException {

    public AccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}