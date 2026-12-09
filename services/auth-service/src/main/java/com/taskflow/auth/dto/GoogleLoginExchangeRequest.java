package com.taskflow.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginExchangeRequest(@NotBlank String code) {
}
