package com.taskflow.task.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

/**
 * Ngoai le nghiep vu co ma status HTTP dinh nghia.
 */
public class TaskBusinessException extends TaskflowException {

    public TaskBusinessException(String message, HttpStatus status) {
        super(status, message);
    }

    public TaskBusinessException(String message) {
        this(message, HttpStatus.BAD_REQUEST);
    }
}