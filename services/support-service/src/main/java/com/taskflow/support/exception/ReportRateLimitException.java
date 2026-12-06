package com.taskflow.support.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ReportRateLimitException extends TaskflowException {
    public ReportRateLimitException() {
        super(HttpStatus.TOO_MANY_REQUESTS, "You can submit at most 10 reports in a 24-hour period");
    }
}
