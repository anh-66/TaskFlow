package com.taskflow.collaboration.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class InvalidConversationException extends TaskflowException {

    public InvalidConversationException(String message) {
        super(HttpStatus.BAD_REQUEST, message);
    }
}
