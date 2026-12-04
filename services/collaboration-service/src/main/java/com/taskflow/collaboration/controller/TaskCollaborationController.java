package com.taskflow.collaboration.controller;

import com.taskflow.collaboration.dto.TaskActivityResponse;
import com.taskflow.collaboration.dto.TaskAttachmentResponse;
import com.taskflow.collaboration.dto.TaskCommentRequest;
import com.taskflow.collaboration.dto.TaskCommentResponse;
import com.taskflow.collaboration.dto.UpdateCommentRequest;
import com.taskflow.collaboration.service.TaskCollaborationService;
import com.taskflow.common.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class TaskCollaborationController {

    private final TaskCollaborationService collaborationService;

    public TaskCollaborationController(TaskCollaborationService collaborationService) {
        this.collaborationService = collaborationService;
    }

    @GetMapping("/tasks/{taskId}/comments")
    public List<TaskCommentResponse> listComments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID taskId) {
        return collaborationService.listComments(taskId, CurrentUser.userId(jwt));
    }

    @PostMapping("/tasks/{taskId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskCommentResponse createComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID taskId,
            @Valid @RequestBody TaskCommentRequest request) {
        return collaborationService.createComment(taskId, CurrentUser.userId(jwt), request);
    }

    @PutMapping("/comments/{commentId}")
    public TaskCommentResponse updateComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID commentId,
            @Valid @RequestBody UpdateCommentRequest request) {
        return collaborationService.updateComment(commentId, CurrentUser.userId(jwt), request);
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID commentId) {
        collaborationService.deleteComment(commentId, CurrentUser.userId(jwt));
    }

    @GetMapping("/tasks/{taskId}/attachments")
    public List<TaskAttachmentResponse> listAttachments(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID taskId) {
        return collaborationService.listAttachments(taskId, CurrentUser.userId(jwt));
    }

    @PostMapping(value = "/tasks/{taskId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public TaskAttachmentResponse uploadAttachment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID taskId,
            @RequestParam("file") MultipartFile file) {
        return collaborationService.uploadAttachment(taskId, CurrentUser.userId(jwt), file);
    }

    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<byte[]> downloadAttachment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID attachmentId) {
        var download = collaborationService.downloadAttachment(attachmentId, CurrentUser.userId(jwt));
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(download.contentType());
        } catch (Exception ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(mediaType)
                .body(download.data());
    }

    @DeleteMapping("/attachments/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAttachment(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID attachmentId) {
        collaborationService.deleteAttachment(attachmentId, CurrentUser.userId(jwt));
    }

    @GetMapping("/tasks/{taskId}/activities")
    public List<TaskActivityResponse> listActivities(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID taskId) {
        return collaborationService.listActivities(taskId, CurrentUser.userId(jwt));
    }
}
