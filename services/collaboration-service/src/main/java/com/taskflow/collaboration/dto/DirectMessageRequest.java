package com.taskflow.collaboration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DirectMessageRequest(
        @NotBlank @Size(max = 4000) String content) {
}
