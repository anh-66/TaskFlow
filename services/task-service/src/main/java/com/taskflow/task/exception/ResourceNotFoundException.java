package com.taskflow.task.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

/**
 * Tai nguyen khong tim tra (404). Dung cho task, project, organization, user...
 */
public class ResourceNotFoundException extends TaskflowException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}