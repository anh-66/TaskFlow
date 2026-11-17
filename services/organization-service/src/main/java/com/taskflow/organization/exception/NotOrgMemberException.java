package com.taskflow.organization.exception;

public class NotOrgMemberException extends AccessDeniedException {
    public NotOrgMemberException(String message) {
        super(message);
    }
}
