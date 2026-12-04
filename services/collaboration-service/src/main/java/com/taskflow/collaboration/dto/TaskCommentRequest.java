package com.taskflow.collaboration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record TaskCommentRequest(
        @NotBlank(message = "Nội dung bình luận không được để trống")
        @Size(max = 4000, message = "Nội dung bình luận tối đa 4000 ký tự")
        String content,
        UUID parentCommentId,
        List<UUID> mentionedUserIds,
        UUID projectId
) {
}
