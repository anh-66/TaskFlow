package com.taskflow.collaboration.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ChatAccessException extends TaskflowException {

    public ChatAccessException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
