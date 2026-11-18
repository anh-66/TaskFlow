package com.taskflow.project.entity;

/**
 * Organization roles, shared between project-service and organization-service.
 * Mirrors the org-service enum without creating a cross-module dependency.
 */
public enum OrgRole {
    ORGANIZATION_OWNER,
    MEMBER
}
