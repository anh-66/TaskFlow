package com.taskflow.organization.exception;

public class InvitationExpiredException extends UnprocessableEntityException {
    public InvitationExpiredException(String message) {
        super(message);
    }
}
