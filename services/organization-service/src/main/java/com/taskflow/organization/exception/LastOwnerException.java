package com.taskflow.organization.exception;

public class LastOwnerException extends UnprocessableEntityException {
    public LastOwnerException(String message) {
        super(message);
    }
}
