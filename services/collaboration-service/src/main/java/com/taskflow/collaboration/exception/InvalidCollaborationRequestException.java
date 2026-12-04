package com.taskflow.collaboration.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class InvalidCollaborationRequestException extends TaskflowException {

    public InvalidCollaborationRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
