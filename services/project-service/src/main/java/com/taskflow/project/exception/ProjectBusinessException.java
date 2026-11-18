package com.taskflow.project.exception;

import com.taskflow.common.exception.TaskflowException;
import org.springframework.http.HttpStatus;

/**
 * Ngoại lệ vi phạm quy tắc nghiệp vụ project, trả HTTP 422 Unprocessable Entity.
 * Tuân thủ cùng mẫu với {@link ResourceNotFoundException}.
 */
public class ProjectBusinessException extends TaskflowException {

    public ProjectBusinessException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
