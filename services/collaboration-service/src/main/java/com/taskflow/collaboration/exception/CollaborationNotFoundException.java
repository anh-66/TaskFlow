package com.taskflow.collaboration.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class CollaborationNotFoundException extends TaskflowException {

    public CollaborationNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
