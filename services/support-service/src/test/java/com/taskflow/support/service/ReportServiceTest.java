package com.taskflow.support.service;

import com.taskflow.support.dto.CreateCommentRequest;
import com.taskflow.support.dto.CreateReportRequest;
import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportComment;
import com.taskflow.support.entity.ReportEvent;
import com.taskflow.support.entity.ReportEventType;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import com.taskflow.support.exception.ReportNotFoundException;
import com.taskflow.support.exception.ReportRateLimitException;
import com.taskflow.support.exception.ReportRuleViolationException;
import com.taskflow.support.repository.ReportCommentRepository;
import com.taskflow.support.repository.ReportEventRepository;
import com.taskflow.support.repository.ReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    @Mock
    private ReportRepository reportRepository;
    @Mock
    private ReportCommentRepository commentRepository;
    @Mock
    private ReportEventRepository eventRepository;

    private ReportService reportService;
    private final UUID reporterId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        reportService = new ReportService(
                reportRepository,
                commentRepository,
                eventRepository,
                Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC));
    }

    @Test
    void createsReportForAuthenticatedUserAndRecordsCreatedEvent() {
        CreateReportRequest request = new CreateReportRequest(
                ReportType.BUG, "Title", "Raw <description>", null, null, null);
        when(reportRepository.countByReporterUserIdAndCreatedAtGreaterThanEqual(any(), any())).thenReturn(0L);
        when(reportRepository.save(any(Report.class))).thenAnswer(invocation -> {
            Report report = invocation.getArgument(0);
            return report;
        });

        Report created = reportService.create(reporterId, request);

        assertThat(created.getReporterUserId()).isEqualTo(reporterId);
        assertThat(created.getDescription()).isEqualTo("Raw <description>");
        assertThat(created.getStatus()).isEqualTo(ReportStatus.OPEN);
        ArgumentCaptor<ReportEvent> eventCaptor = ArgumentCaptor.forClass(ReportEvent.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo(ReportEventType.CREATED);
        assertThat(eventCaptor.getValue().getActorUserId()).isEqualTo(reporterId);
    }

    @Test
    void rejectsSubmissionAfterTenReportsInLastTwentyFourHours() {
        when(reportRepository.countByReporterUserIdAndCreatedAtGreaterThanEqual(any(), any())).thenReturn(10L);

        assertThatThrownBy(() -> reportService.create(reporterId,
                new CreateReportRequest(ReportType.OTHER, "Title", "Description", null, null, null)))
                .isInstanceOf(ReportRateLimitException.class);
        verify(reportRepository, never()).save(any(Report.class));
    }

    @Test
    void otherUsersCannotReadReportsAndClosedReportsRejectComments() {
        UUID reportId = UUID.randomUUID();
        when(reportRepository.findByIdAndReporterUserId(reportId, reporterId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.getOwn(reporterId, reportId))
                .isInstanceOf(ReportNotFoundException.class);
        assertThatThrownBy(() -> reportService.addOwnComment(
                reporterId, reportId, new CreateCommentRequest("Reply")))
                .isInstanceOf(ReportNotFoundException.class);

        Report report = new Report();
        report.setStatus(ReportStatus.RESOLVED);
        when(reportRepository.findByIdAndReporterUserId(reportId, reporterId)).thenReturn(Optional.of(report));
        assertThatThrownBy(() -> reportService.addOwnComment(
                reporterId, reportId, new CreateCommentRequest("Reply")))
                .isInstanceOf(ReportRuleViolationException.class);
        verify(commentRepository, never()).save(any(ReportComment.class));
    }

    @Test
    void listsOnlyOwnedReportsAndExcludesInternalCommentsOnDetail() {
        Report report = new Report();
        report.setCreatedAt(java.time.LocalDateTime.now(Clock.systemUTC()));
        when(reportRepository.findByReporterUserIdOrderByCreatedAtDesc(any(), any()))
                .thenReturn(new PageImpl<>(List.of(report)));
        when(reportRepository.findByIdAndReporterUserId(any(), any())).thenReturn(Optional.of(report));
        when(commentRepository.findByReport_IdAndInternalFalseOrderByCreatedAtAsc(any()))
                .thenReturn(List.of());

        assertThat(reportService.listOwn(reporterId, null, 0, 10).getContent())
                .containsExactly(report);
        assertThat(reportService.getOwn(reporterId, UUID.randomUUID()).comments()).isEmpty();
        verify(reportRepository).findByReporterUserIdOrderByCreatedAtDesc(
                reporterId, PageRequest.of(0, 10,
                        org.springframework.data.domain.Sort.by(
                                org.springframework.data.domain.Sort.Direction.DESC, "createdAt")));
        verify(commentRepository).findByReport_IdAndInternalFalseOrderByCreatedAtAsc(any());
    }
}
