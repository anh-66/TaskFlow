package com.taskflow.collaboration.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class CollaborationAccessException extends TaskflowException {

    public CollaborationAccessException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
