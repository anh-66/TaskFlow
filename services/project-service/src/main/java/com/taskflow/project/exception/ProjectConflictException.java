package com.taskflow.project.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ProjectConflictException extends TaskflowException {

    public ProjectConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
