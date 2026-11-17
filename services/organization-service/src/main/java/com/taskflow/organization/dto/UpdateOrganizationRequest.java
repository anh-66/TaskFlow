package com.taskflow.organization.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateOrganizationRequest(
        @Size(max = 100)
        @Pattern(regexp = "(?s).*\\S.*", message = "name must not be blank")
        String name,
        @Size(max = 500) String description) {

    @AssertTrue(message = "At least one field must be provided")
    @JsonIgnore
    public boolean isAtLeastOneFieldProvided() {
        return name != null || description != null;
    }
}
