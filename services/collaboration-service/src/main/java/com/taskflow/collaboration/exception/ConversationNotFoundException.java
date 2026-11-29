package com.taskflow.collaboration.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ConversationNotFoundException extends TaskflowException {

    public ConversationNotFoundException() {
        super(HttpStatus.NOT_FOUND, "Conversation not found");
    }
}
