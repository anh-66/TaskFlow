package com.taskflow.support.dto;

import com.taskflow.support.entity.AuthorType;
import com.taskflow.support.entity.ReportComment;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReportCommentResponse(
        UUID id,
        UUID authorUserId,
        AuthorType authorType,
        String content,
        boolean internal,
        LocalDateTime createdAt) {

    public static ReportCommentResponse from(ReportComment comment) {
        return new ReportCommentResponse(
                comment.getId(),
                comment.getAuthorUserId(),
                comment.getAuthorType(),
                comment.getContent(),
                comment.isInternal(),
                comment.getCreatedAt());
    }
}
