package com.taskflow.support.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ReportRuleViolationException extends TaskflowException {
    public ReportRuleViolationException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
