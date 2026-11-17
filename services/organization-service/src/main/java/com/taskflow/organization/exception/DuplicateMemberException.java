package com.taskflow.organization.exception;

public class DuplicateMemberException extends ResourceConflictException {
    public DuplicateMemberException(String message) {
        super(message);
    }
}
