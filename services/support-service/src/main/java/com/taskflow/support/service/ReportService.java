package com.taskflow.support.service;

import com.taskflow.support.dto.CreateCommentRequest;
import com.taskflow.support.dto.CreateReportRequest;
import com.taskflow.support.dto.ReportCommentResponse;
import com.taskflow.support.dto.ReportDetailsResponse;
import com.taskflow.support.entity.AuthorType;
import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportComment;
import com.taskflow.support.entity.ReportEvent;
import com.taskflow.support.entity.ReportEventType;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.exception.ReportNotFoundException;
import com.taskflow.support.exception.ReportRateLimitException;
import com.taskflow.support.exception.ReportRuleViolationException;
import com.taskflow.support.repository.ReportCommentRepository;
import com.taskflow.support.repository.ReportEventRepository;
import com.taskflow.support.repository.ReportRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class ReportService {
    private static final int MAX_REPORTS_PER_DAY = 10;

    private final ReportRepository reportRepository;
    private final ReportCommentRepository commentRepository;
    private final ReportEventRepository eventRepository;
    private final Clock clock;

    public ReportService(
            ReportRepository reportRepository,
            ReportCommentRepository commentRepository,
            ReportEventRepository eventRepository,
            Clock clock) {
        this.reportRepository = reportRepository;
        this.commentRepository = commentRepository;
        this.eventRepository = eventRepository;
        this.clock = clock;
    }

    @Transactional
    public Report create(UUID reporterUserId, CreateReportRequest request) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (reportRepository.countByReporterUserIdAndCreatedAtGreaterThanEqual(
                reporterUserId, now.minusHours(24)) >= MAX_REPORTS_PER_DAY) {
            throw new ReportRateLimitException();
        }

        Report report = new Report();
        report.setReporterUserId(reporterUserId);
        report.setType(request.type());
        report.setTitle(request.title());
        // Store the submitted text verbatim; clients must escape it when rendering.
        report.setDescription(request.description());
        report.setPageUrl(request.pageUrl());
        report.setOrganizationId(request.organizationId());
        report.setProjectId(request.projectId());
        report.setStatus(ReportStatus.OPEN);
        report.setCreatedAt(now);
        Report saved = reportRepository.save(report);
        recordEvent(saved, reporterUserId, ReportEventType.CREATED, null, ReportStatus.OPEN.name());
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<Report> listOwn(UUID reporterUserId, ReportStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(
                page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        if (status == null) {
            return reportRepository.findByReporterUserIdOrderByCreatedAtDesc(reporterUserId, pageable);
        }
        return reportRepository.findByReporterUserIdAndStatusOrderByCreatedAtDesc(
                reporterUserId, status, pageable);
    }

    @Transactional(readOnly = true)
    public ReportDetailsResponse getOwn(UUID reporterUserId, UUID reportId) {
        Report report = reportRepository.findByIdAndReporterUserId(reportId, reporterUserId)
                .orElseThrow(ReportNotFoundException::new);
        List<ReportCommentResponse> comments = commentRepository
                .findByReport_IdAndInternalFalseOrderByCreatedAtAsc(reportId)
                .stream()
                .map(ReportCommentResponse::from)
                .toList();
        return ReportDetailsResponse.from(report, comments);
    }

    @Transactional
    public ReportCommentResponse addOwnComment(
            UUID reporterUserId, UUID reportId, CreateCommentRequest request) {
        Report report = reportRepository.findByIdAndReporterUserId(reportId, reporterUserId)
                .orElseThrow(ReportNotFoundException::new);
        if (report.getStatus() == ReportStatus.RESOLVED || report.getStatus() == ReportStatus.REJECTED) {
            throw new ReportRuleViolationException("Comments cannot be added to a closed report");
        }

        ReportComment comment = new ReportComment();
        comment.setReport(report);
        comment.setAuthorUserId(reporterUserId);
        comment.setAuthorType(AuthorType.USER);
        comment.setContent(request.content());
        comment.setInternal(false);
        ReportComment saved = commentRepository.save(comment);
        recordEvent(report, reporterUserId, ReportEventType.COMMENTED, null, AuthorType.USER.name());
        return ReportCommentResponse.from(saved);
    }

    private void recordEvent(
            Report report, UUID actorUserId, ReportEventType eventType, String oldValue, String newValue) {
        ReportEvent event = new ReportEvent();
        event.setReport(report);
        event.setActorUserId(actorUserId);
        event.setEventType(eventType);
        event.setOldValue(oldValue);
        event.setNewValue(newValue);
        eventRepository.save(event);
    }
}
