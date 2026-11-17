package com.taskflow.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Ngoại lệ được ném khi gọi service bên thứ ba (ví dụ Organization Service)
 * bị lỗi mạng, thời gian chờ quá hạn, hoặc service trả về 5xx.
 *
 * <p>HTTP phản hồi tương ứng: 503 Service Unavailable.</p>
 */
public class ServiceUnavailableException extends TaskflowException {

    public ServiceUnavailableException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }
}
