package com.taskflow.support.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdminCommentRequest(
        @NotBlank @Size(max = 2000) String content,
        boolean internal) {
}
