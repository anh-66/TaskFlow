package com.taskflow.organization.exception;

public class InsufficientOrgRoleException extends AccessDeniedException {
    public InsufficientOrgRoleException(String message) {
        super(message);
    }
}
