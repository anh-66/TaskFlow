package com.taskflow.support.service;

import com.taskflow.support.dto.AdminCommentRequest;
import com.taskflow.support.dto.AdminReportDetailsResponse;
import com.taskflow.support.dto.AdminReportPatchRequest;
import com.taskflow.support.dto.ReportCommentResponse;
import com.taskflow.support.dto.ReportEventResponse;
import com.taskflow.support.entity.AuthorType;
import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportComment;
import com.taskflow.support.entity.ReportEvent;
import com.taskflow.support.entity.ReportEventType;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import com.taskflow.support.exception.ReportNotFoundException;
import com.taskflow.support.exception.ReportRuleViolationException;
import com.taskflow.support.repository.ReportCommentRepository;
import com.taskflow.support.repository.ReportEventRepository;
import com.taskflow.support.repository.ReportRepository;
import com.taskflow.support.repository.ReportSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class AdminReportService {
    private final ReportRepository reportRepository;
    private final ReportCommentRepository commentRepository;
    private final ReportEventRepository eventRepository;
    private final SupportAccessService supportAccessService;
    private final Clock clock;

    public AdminReportService(
            ReportRepository reportRepository,
            ReportCommentRepository commentRepository,
            ReportEventRepository eventRepository,
            SupportAccessService supportAccessService,
            Clock clock) {
        this.reportRepository = reportRepository;
        this.commentRepository = commentRepository;
        this.eventRepository = eventRepository;
        this.supportAccessService = supportAccessService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<Report> search(
            ReportStatus status,
            ReportType type,
            LocalDate createdFrom,
            LocalDate createdTo,
            String query,
            UUID assignedAdminId,
            int page,
            int size,
            String sort) {
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new IllegalArgumentException("createdFrom must be on or before createdTo");
        }
        String sortField = switch (sort) {
            case "createdAt" -> "createdAt";
            case "updatedAt" -> "updatedAt";
            default -> throw new IllegalArgumentException("sort must be createdAt or updatedAt");
        };
        validatePage(page, size);
        return reportRepository.findAll(
                ReportSpecifications.adminFilters(status, type, createdFrom, createdTo, query, assignedAdminId),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, sortField)));
    }

    @Transactional(readOnly = true)
    public AdminReportDetailsResponse details(UUID reportId) {
        Report report = getReport(reportId);
        List<ReportCommentResponse> comments = commentRepository
                .findByReport_IdOrderByCreatedAtAsc(reportId)
                .stream()
                .map(ReportCommentResponse::from)
                .toList();
        List<ReportEventResponse> events = eventRepository
                .findByReport_IdOrderByCreatedAtAsc(reportId)
                .stream()
                .map(ReportEventResponse::from)
                .toList();
        return AdminReportDetailsResponse.from(report, comments, events);
    }

    @Transactional
    public Report update(UUID adminId, UUID reportId, AdminReportPatchRequest request) {
        Report report = getReport(reportId);
        boolean statusChanged = false;

        if (request.isStatusSpecified()) {
            ReportStatus nextStatus = request.getStatus();
            if (nextStatus == null) {
                throw new ReportRuleViolationException("status cannot be null");
            }
            if (nextStatus != report.getStatus()) {
                validateTransition(report.getStatus(), nextStatus, request);
                ReportStatus oldStatus = report.getStatus();
                report.setStatus(nextStatus);
                LocalDateTime now = LocalDateTime.now(clock);
                report.setResolvedAt(nextStatus == ReportStatus.RESOLVED ? now : null);
                recordEvent(report, adminId, ReportEventType.STATUS_CHANGED,
                        oldStatus.name(), nextStatus.name());
                statusChanged = true;
            }
        }

        if (request.isAssignedAdminIdSpecified()
                && !Objects.equals(report.getAssignedAdminId(), request.getAssignedAdminId())) {
            UUID assignedAdminId = request.getAssignedAdminId();
            if (assignedAdminId != null) {
                supportAccessService.requireAdmin(assignedAdminId);
            }
            String oldValue = valueOf(report.getAssignedAdminId());
            report.setAssignedAdminId(assignedAdminId);
            recordEvent(report, adminId, ReportEventType.ASSIGNED,
                    oldValue, valueOf(assignedAdminId));
        }

        if (request.isResolutionNoteSpecified()
                && !Objects.equals(report.getResolutionNote(), request.getResolutionNote())) {
            if (report.getStatus() == ReportStatus.RESOLVED || report.getStatus() == ReportStatus.REJECTED) {
                if (!StringUtils.hasText(request.getResolutionNote())) {
                    throw new ReportRuleViolationException("resolutionNote cannot be empty for a closed report");
                }
            }
            String oldValue = valueOf(report.getResolutionNote());
            report.setResolutionNote(request.getResolutionNote());
            recordEvent(report, adminId, ReportEventType.RESOLUTION_NOTE_CHANGED,
                    truncate(oldValue), truncate(valueOf(request.getResolutionNote())));
        }

        if (statusChanged) {
            onReportStatusChanged(report);
        }
        return reportRepository.save(report);
    }

    @Transactional
    public ReportCommentResponse addComment(UUID adminId, UUID reportId, AdminCommentRequest request) {
        Report report = getReport(reportId);
        ReportComment comment = new ReportComment();
        comment.setReport(report);
        comment.setAuthorUserId(adminId);
        comment.setAuthorType(AuthorType.ADMIN);
        comment.setContent(request.content());
        comment.setInternal(request.internal());
        ReportComment saved = commentRepository.save(comment);
        recordEvent(report, adminId, ReportEventType.COMMENTED, null,
                request.internal() ? "ADMIN_INTERNAL" : "ADMIN_PUBLIC");
        return ReportCommentResponse.from(saved);
    }

    private void validateTransition(
            ReportStatus current, ReportStatus next, AdminReportPatchRequest request) {
        boolean valid = switch (current) {
            case OPEN -> next == ReportStatus.IN_PROGRESS || next == ReportStatus.REJECTED;
            case IN_PROGRESS -> next == ReportStatus.RESOLVED || next == ReportStatus.REJECTED;
            case RESOLVED, REJECTED -> next == ReportStatus.IN_PROGRESS;
        };
        if (!valid) {
            throw new ReportRuleViolationException(
                    "Invalid report status transition from " + current + " to " + next);
        }
        if ((next == ReportStatus.RESOLVED || next == ReportStatus.REJECTED)
                && !StringUtils.hasText(request.getResolutionNote())) {
            throw new ReportRuleViolationException("A resolutionNote is required when closing a report");
        }
    }

    private Report getReport(UUID reportId) {
        return reportRepository.findById(reportId).orElseThrow(ReportNotFoundException::new);
    }

    private void recordEvent(
            Report report,
            UUID actorUserId,
            ReportEventType eventType,
            String oldValue,
            String newValue) {
        ReportEvent event = new ReportEvent();
        event.setReport(report);
        event.setActorUserId(actorUserId);
        event.setEventType(eventType);
        event.setOldValue(oldValue);
        event.setNewValue(newValue);
        eventRepository.save(event);
    }

    private String valueOf(Object value) {
        return value == null ? null : value.toString();
    }

    private String truncate(String value) {
        return value == null || value.length() <= 100 ? value : value.substring(0, 100);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }

    private void onReportStatusChanged(Report report) {
        // TODO: publish ReportStatusChanged when RabbitMQ integration is added.
    }
}
