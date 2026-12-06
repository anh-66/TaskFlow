package com.taskflow.support.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

public class ReportNotFoundException extends TaskflowException {
    public ReportNotFoundException() {
        super(HttpStatus.NOT_FOUND, "Report was not found");
    }
}
