package com.taskflow.organization.exception;

public class InvitationInvalidException extends UnprocessableEntityException {
    public InvitationInvalidException(String message) {
        super(message);
    }
}
