package com.taskflow.collaboration.service;

import com.taskflow.collaboration.client.NotificationClient;
import com.taskflow.collaboration.client.TaskClient;
import com.taskflow.collaboration.dto.NotificationEventRequest;
import com.taskflow.collaboration.dto.TaskAccessResponse;
import com.taskflow.collaboration.dto.TaskActivityResponse;
import com.taskflow.collaboration.dto.TaskAttachmentResponse;
import com.taskflow.collaboration.dto.TaskCommentRequest;
import com.taskflow.collaboration.dto.TaskCommentResponse;
import com.taskflow.collaboration.dto.UpdateCommentRequest;
import com.taskflow.collaboration.exception.CollaborationAccessException;
import com.taskflow.collaboration.exception.CollaborationNotFoundException;
import com.taskflow.collaboration.exception.InvalidCollaborationRequestException;
import com.taskflow.common.exception.ServiceUnavailableException;
import feign.FeignException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class TaskCollaborationService {

    private static final long MAX_ATTACHMENT_SIZE = 5 * 1024 * 1024; // 5 MB

    public record AttachmentDownload(String fileName, String contentType, byte[] data) {
    }

    private final JdbcTemplate jdbcTemplate;
    private final TaskClient taskClient;
    private final NotificationClient notificationClient;

    public TaskCollaborationService(
            JdbcTemplate jdbcTemplate,
            TaskClient taskClient,
            NotificationClient notificationClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.taskClient = taskClient;
        this.notificationClient = notificationClient;
    }

    @Transactional(readOnly = true)
    public List<TaskCommentResponse> listComments(UUID taskId, UUID currentUserId) {
        requireTaskAccess(taskId, currentUserId);
        return jdbcTemplate.query("""
                SELECT id, task_id, parent_comment_id, author_user_id, content, is_edited, created_at, updated_at
                FROM task_comments
                WHERE task_id = ?
                ORDER BY created_at ASC
                """,
                (rs, rowNum) -> new TaskCommentResponse(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("task_id")),
                        rs.getString("parent_comment_id") != null
                                ? UUID.fromString(rs.getString("parent_comment_id"))
                                : null,
                        UUID.fromString(rs.getString("author_user_id")),
                        rs.getString("content"),
                        rs.getBoolean("is_edited"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()),
                taskId.toString());
    }

    @Transactional
    public TaskCommentResponse createComment(UUID taskId, UUID currentUserId, TaskCommentRequest request) {
        TaskAccessResponse access = requireTaskAccess(taskId, currentUserId);
        String content = requireNonBlankContent(request.content());

        String parentIdStr = null;
        if (request.parentCommentId() != null) {
            Integer parentCount = jdbcTemplate.queryForObject("""
                    SELECT COUNT(*) FROM task_comments
                    WHERE id = ? AND task_id = ?
                    """, Integer.class, request.parentCommentId().toString(), taskId.toString());
            if (parentCount == null || parentCount == 0) {
                throw new CollaborationNotFoundException("Bình luận cha không tồn tại trong công việc này");
            }
            parentIdStr = request.parentCommentId().toString();
        }

        UUID commentId = UUID.randomUUID();
        LocalDateTime now = nowUtc();
        Timestamp ts = Timestamp.valueOf(now);

        jdbcTemplate.update("""
                INSERT INTO task_comments (
                    id, task_id, parent_comment_id, author_user_id, content, is_edited, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                commentId.toString(),
                taskId.toString(),
                parentIdStr,
                currentUserId.toString(),
                content,
                false,
                ts,
                ts);

        String actionType = parentIdStr != null ? "COMMENT_REPLIED" : "COMMENT_CREATED";
        String summary = parentIdStr != null
                ? "Đã trả lời một bình luận"
                : "Đã thêm bình luận mới";
        recordActivity(taskId, currentUserId, actionType, commentId, summary, now);
        notifyMentionedUsers(
                taskId,
                request.projectId(),
                access.organizationId(),
                currentUserId,
                content,
                request.mentionedUserIds());

        return new TaskCommentResponse(
                commentId,
                taskId,
                request.parentCommentId(),
                currentUserId,
                content,
                false,
                now,
                now);
    }

    @Transactional
    public TaskCommentResponse updateComment(UUID commentId, UUID currentUserId, UpdateCommentRequest request) {
        String content = requireNonBlankContent(request.content());
        TaskCommentResponse existing = findCommentOrThrow(commentId);
        requireTaskAccess(existing.taskId(), currentUserId);

        if (!existing.authorUserId().equals(currentUserId)) {
            throw new CollaborationAccessException("Bạn chỉ có thể chỉnh sửa bình luận của chính mình");
        }

        LocalDateTime now = nowUtc();
        jdbcTemplate.update("""
                UPDATE task_comments
                SET content = ?, is_edited = TRUE, updated_at = ?
                WHERE id = ?
                """,
                content,
                Timestamp.valueOf(now),
                commentId.toString());

        recordActivity(existing.taskId(), currentUserId, "COMMENT_UPDATED", commentId,
                "Đã chỉnh sửa một bình luận", now);

        return new TaskCommentResponse(
                existing.id(),
                existing.taskId(),
                existing.parentCommentId(),
                existing.authorUserId(),
                content,
                true,
                existing.createdAt(),
                now);
    }

    @Transactional
    public void deleteComment(UUID commentId, UUID currentUserId) {
        TaskCommentResponse existing = findCommentOrThrow(commentId);
        TaskAccessResponse access = requireTaskAccess(existing.taskId(), currentUserId);

        if (!existing.authorUserId().equals(currentUserId) && !access.canManage()) {
            throw new CollaborationAccessException("Bạn không có quyền xóa bình luận này");
        }

        jdbcTemplate.update("DELETE FROM task_comments WHERE id = ?", commentId.toString());
        recordActivity(existing.taskId(), currentUserId, "COMMENT_DELETED", commentId,
                "Đã xóa một bình luận", nowUtc());
    }

    @Transactional(readOnly = true)
    public List<TaskAttachmentResponse> listAttachments(UUID taskId, UUID currentUserId) {
        requireTaskAccess(taskId, currentUserId);
        return jdbcTemplate.query("""
                SELECT id, task_id, uploaded_by, file_name, content_type, file_size, created_at
                FROM task_attachments
                WHERE task_id = ?
                ORDER BY created_at DESC
                """,
                (rs, rowNum) -> new TaskAttachmentResponse(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("task_id")),
                        UUID.fromString(rs.getString("uploaded_by")),
                        rs.getString("file_name"),
                        rs.getString("content_type"),
                        rs.getLong("file_size"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                taskId.toString());
    }

    @Transactional
    public TaskAttachmentResponse uploadAttachment(UUID taskId, UUID currentUserId, MultipartFile file) {
        requireTaskAccess(taskId, currentUserId);
        if (file == null || file.isEmpty()) {
            throw new InvalidCollaborationRequestException("Vui lòng chọn tệp đính kèm");
        }
        if (file.getSize() > MAX_ATTACHMENT_SIZE) {
            throw new InvalidCollaborationRequestException("Kích thước tệp đính kèm tối đa 5 MB");
        }

        String rawName = file.getOriginalFilename();
        String fileName = (rawName == null || rawName.isBlank()) ? "attachment" : rawName.trim();
        if (fileName.length() > 255) {
            fileName = fileName.substring(0, 255);
        }
        String contentType = (file.getContentType() == null || file.getContentType().isBlank())
                ? "application/octet-stream"
                : file.getContentType();

        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidCollaborationRequestException("Không thể đọc dữ liệu tệp đính kèm");
        }

        UUID attachmentId = UUID.randomUUID();
        LocalDateTime now = nowUtc();

        jdbcTemplate.update("""
                INSERT INTO task_attachments (
                    id, task_id, uploaded_by, file_name, content_type, file_size, data, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                attachmentId.toString(),
                taskId.toString(),
                currentUserId.toString(),
                fileName,
                contentType,
                file.getSize(),
                data,
                Timestamp.valueOf(now));

        recordActivity(taskId, currentUserId, "ATTACHMENT_UPLOADED", attachmentId,
                "Đã tải lên tệp: " + fileName, now);

        return new TaskAttachmentResponse(
                attachmentId,
                taskId,
                currentUserId,
                fileName,
                contentType,
                file.getSize(),
                now);
    }

    @Transactional(readOnly = true)
    public AttachmentDownload downloadAttachment(UUID attachmentId, UUID currentUserId) {
        List<AttachmentDownloadRecord> rows = jdbcTemplate.query("""
                SELECT task_id, file_name, content_type, data
                FROM task_attachments
                WHERE id = ?
                """,
                (rs, rowNum) -> new AttachmentDownloadRecord(
                        UUID.fromString(rs.getString("task_id")),
                        rs.getString("file_name"),
                        rs.getString("content_type"),
                        rs.getBytes("data")),
                attachmentId.toString());

        if (rows.isEmpty()) {
            throw new CollaborationNotFoundException("Không tìm thấy tệp đính kèm");
        }

        AttachmentDownloadRecord record = rows.getFirst();
        requireTaskAccess(record.taskId(), currentUserId);
        return new AttachmentDownload(record.fileName(), record.contentType(), record.data());
    }

    @Transactional
    public void deleteAttachment(UUID attachmentId, UUID currentUserId) {
        List<TaskAttachmentResponse> rows = jdbcTemplate.query("""
                SELECT id, task_id, uploaded_by, file_name, content_type, file_size, created_at
                FROM task_attachments
                WHERE id = ?
                """,
                (rs, rowNum) -> new TaskAttachmentResponse(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("task_id")),
                        UUID.fromString(rs.getString("uploaded_by")),
                        rs.getString("file_name"),
                        rs.getString("content_type"),
                        rs.getLong("file_size"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                attachmentId.toString());

        if (rows.isEmpty()) {
            throw new CollaborationNotFoundException("Không tìm thấy tệp đính kèm");
        }

        TaskAttachmentResponse existing = rows.getFirst();
        TaskAccessResponse access = requireTaskAccess(existing.taskId(), currentUserId);

        if (!existing.uploadedBy().equals(currentUserId) && !access.canManage()) {
            throw new CollaborationAccessException("Bạn không có quyền xóa tệp đính kèm này");
        }

        jdbcTemplate.update("DELETE FROM task_attachments WHERE id = ?", attachmentId.toString());
        recordActivity(existing.taskId(), currentUserId, "ATTACHMENT_DELETED", attachmentId,
                "Đã xóa tệp: " + existing.fileName(), nowUtc());
    }

    @Transactional(readOnly = true)
    public List<TaskActivityResponse> listActivities(UUID taskId, UUID currentUserId) {
        requireTaskAccess(taskId, currentUserId);
        return jdbcTemplate.query("""
                SELECT id, task_id, actor_user_id, action_type, target_id, summary, created_at
                FROM task_activities
                WHERE task_id = ?
                ORDER BY created_at DESC
                """,
                (rs, rowNum) -> new TaskActivityResponse(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("task_id")),
                        UUID.fromString(rs.getString("actor_user_id")),
                        rs.getString("action_type"),
                        rs.getString("target_id") != null
                                ? UUID.fromString(rs.getString("target_id"))
                                : null,
                        rs.getString("summary"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                taskId.toString());
    }

    private void notifyMentionedUsers(
            UUID taskId,
            UUID projectId,
            UUID organizationId,
            UUID actorUserId,
            String content,
            List<UUID> mentionedUserIds) {
        if (mentionedUserIds == null || mentionedUserIds.isEmpty()) {
            return;
        }
        Set<UUID> uniqueRecipients = new HashSet<>(mentionedUserIds);
        uniqueRecipients.remove(actorUserId);
        String snippet = content.length() > 120 ? content.substring(0, 120) + "..." : content;

        for (UUID recipientId : uniqueRecipients) {
            try {
                notificationClient.createEvent(new NotificationEventRequest(
                        recipientId,
                        "COMMENT_MENTION",
                        taskId,
                        null,
                        projectId,
                        organizationId,
                        actorUserId,
                        snippet));
            } catch (Exception ignored) {
                // Không làm gián đoạn tạo bình luận nếu notification-service tạm thời lỗi
            }
        }
    }

    private TaskCommentResponse findCommentOrThrow(UUID commentId) {
        List<TaskCommentResponse> rows = jdbcTemplate.query("""
                SELECT id, task_id, parent_comment_id, author_user_id, content, is_edited, created_at, updated_at
                FROM task_comments
                WHERE id = ?
                """,
                (rs, rowNum) -> new TaskCommentResponse(
                        UUID.fromString(rs.getString("id")),
                        UUID.fromString(rs.getString("task_id")),
                        rs.getString("parent_comment_id") != null
                                ? UUID.fromString(rs.getString("parent_comment_id"))
                                : null,
                        UUID.fromString(rs.getString("author_user_id")),
                        rs.getString("content"),
                        rs.getBoolean("is_edited"),
                        rs.getTimestamp("created_at").toLocalDateTime(),
                        rs.getTimestamp("updated_at").toLocalDateTime()),
                commentId.toString());

        if (rows.isEmpty()) {
            throw new CollaborationNotFoundException("Không tìm thấy bình luận");
        }
        return rows.getFirst();
    }

    private TaskAccessResponse requireTaskAccess(UUID taskId, UUID userId) {
        try {
            return taskClient.getTaskAccess(taskId.toString(), userId);
        } catch (FeignException.NotFound ex) {
            throw new CollaborationNotFoundException("Không tìm thấy công việc");
        } catch (FeignException.Forbidden ex) {
            throw new CollaborationAccessException("Bạn không có quyền truy cập công việc này");
        } catch (FeignException ex) {
            throw new ServiceUnavailableException("Task service is unavailable", ex);
        }
    }

    private void recordActivity(
            UUID taskId,
            UUID actorUserId,
            String actionType,
            UUID targetId,
            String summary,
            LocalDateTime createdAt) {
        String safeSummary = summary.length() > 500 ? summary.substring(0, 500) : summary;
        jdbcTemplate.update("""
                INSERT INTO task_activities (
                    id, task_id, actor_user_id, action_type, target_id, summary, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                taskId.toString(),
                actorUserId.toString(),
                actionType,
                targetId != null ? targetId.toString() : null,
                safeSummary,
                Timestamp.valueOf(createdAt));
    }

    private static String requireNonBlankContent(String content) {
        if (content == null || content.isBlank()) {
            throw new InvalidCollaborationRequestException("Nội dung bình luận không được để trống");
        }
        return content.trim();
    }

    private static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private record AttachmentDownloadRecord(UUID taskId, String fileName, String contentType, byte[] data) {
    }
}
