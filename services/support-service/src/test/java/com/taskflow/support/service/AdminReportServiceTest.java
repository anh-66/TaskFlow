package com.taskflow.support.service;

import com.taskflow.support.dto.AdminCommentRequest;
import com.taskflow.support.dto.AdminReportPatchRequest;
import com.taskflow.support.entity.AuthorType;
import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportComment;
import com.taskflow.support.entity.ReportEvent;
import com.taskflow.support.entity.ReportEventType;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminReportServiceTest {
    @Mock
    private ReportRepository reportRepository;
    @Mock
    private ReportCommentRepository commentRepository;
    @Mock
    private ReportEventRepository eventRepository;
    @Mock
    private SupportAccessService supportAccessService;

    private AdminReportService service;
    private final UUID adminId = UUID.randomUUID();
    private final UUID reportId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new AdminReportService(
                reportRepository,
                commentRepository,
                eventRepository,
                supportAccessService,
                Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC));
        lenient().when(reportRepository.save(any(Report.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void allowsEverySpecifiedForwardAndReopenTransitionAndRecordsHistory() {
        assertTransition(ReportStatus.OPEN, ReportStatus.IN_PROGRESS, null);
        assertTransition(ReportStatus.OPEN, ReportStatus.REJECTED, "Not actionable");
        assertTransition(ReportStatus.IN_PROGRESS, ReportStatus.RESOLVED, "Fixed");
        assertTransition(ReportStatus.IN_PROGRESS, ReportStatus.REJECTED, "Not actionable");
        assertTransition(ReportStatus.RESOLVED, ReportStatus.IN_PROGRESS, null);
        assertTransition(ReportStatus.REJECTED, ReportStatus.IN_PROGRESS, null);
    }

    @Test
    void rejectsUnsupportedTransitionsAndMissingResolutionNote() {
        assertInvalidTransition(ReportStatus.OPEN, ReportStatus.RESOLVED, "No note");
        assertInvalidTransition(ReportStatus.OPEN, ReportStatus.RESOLVED, "note");
        assertInvalidTransition(ReportStatus.RESOLVED, ReportStatus.REJECTED, "note");
        assertThatThrownBy(() -> updateFrom(ReportStatus.IN_PROGRESS, patch(ReportStatus.RESOLVED, null)))
                .isInstanceOf(ReportRuleViolationException.class)
                .hasMessageContaining("resolutionNote");
    }

    @Test
    void writesAssignmentAndInternalCommentMetadata() {
        UUID assigneeId = UUID.randomUUID();
        Report report = report(ReportStatus.OPEN);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));
        AdminReportPatchRequest patch = new AdminReportPatchRequest();
        patch.setAssignedAdminId(assigneeId);
        service.update(adminId, reportId, patch);

        verify(supportAccessService).requireAdmin(assigneeId);
        ArgumentCaptor<ReportEvent> eventCaptor = ArgumentCaptor.forClass(ReportEvent.class);
        verify(eventRepository).save(eventCaptor.capture());
        assertThat(eventCaptor.getValue().getEventType()).isEqualTo(ReportEventType.ASSIGNED);
        assertThat(eventCaptor.getValue().getNewValue()).isEqualTo(assigneeId.toString());

        when(commentRepository.save(any(ReportComment.class))).thenAnswer(invocation -> {
            ReportComment comment = invocation.getArgument(0);
            return comment;
        });
        service.addComment(adminId, reportId, new AdminCommentRequest("Internal note", true));
        ArgumentCaptor<ReportComment> commentCaptor = ArgumentCaptor.forClass(ReportComment.class);
        verify(commentRepository).save(commentCaptor.capture());
        assertThat(commentCaptor.getValue().isInternal()).isTrue();
        assertThat(commentCaptor.getValue().getAuthorType()).isEqualTo(AuthorType.ADMIN);
    }

    private void assertTransition(ReportStatus current, ReportStatus next, String resolutionNote) {
        Report report = report(current);
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report));
        AdminReportPatchRequest patch = patch(next, resolutionNote);
        clearInvocations(eventRepository);

        Report updated = service.update(adminId, reportId, patch);

        assertThat(updated.getStatus()).isEqualTo(next);
        if (next == ReportStatus.RESOLVED) {
            assertThat(updated.getResolvedAt()).isEqualTo(
                    java.time.LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        } else {
            assertThat(updated.getResolvedAt()).isNull();
        }
        ArgumentCaptor<ReportEvent> eventCaptor = ArgumentCaptor.forClass(ReportEvent.class);
        int eventCount = resolutionNote == null ? 1 : 2;
        verify(eventRepository, times(eventCount)).save(eventCaptor.capture());
        assertThat(eventCaptor.getAllValues())
                .anySatisfy(event -> {
                    assertThat(event.getEventType()).isEqualTo(ReportEventType.STATUS_CHANGED);
                    assertThat(event.getOldValue()).isEqualTo(current.name());
                    assertThat(event.getNewValue()).isEqualTo(next.name());
                });
    }

    private void assertInvalidTransition(
            ReportStatus current, ReportStatus next, String resolutionNote) {
        assertThatThrownBy(() -> updateFrom(current, patch(next, resolutionNote)))
                .isInstanceOf(ReportRuleViolationException.class);
    }

    private Report updateFrom(ReportStatus current, AdminReportPatchRequest request) {
        when(reportRepository.findById(reportId)).thenReturn(Optional.of(report(current)));
        return service.update(adminId, reportId, request);
    }

    private AdminReportPatchRequest patch(ReportStatus status, String resolutionNote) {
        AdminReportPatchRequest patch = new AdminReportPatchRequest();
        patch.setStatus(status);
        if (resolutionNote != null) {
            patch.setResolutionNote(resolutionNote);
        }
        return patch;
    }

    private Report report(ReportStatus status) {
        Report report = new Report();
        report.setReporterUserId(UUID.randomUUID());
        report.setType(ReportType.OTHER);
        report.setTitle("Report");
        report.setDescription("Details");
        report.setStatus(status);
        if (status == ReportStatus.RESOLVED) {
            report.setResolvedAt(java.time.LocalDateTime.of(2025, 1, 1, 0, 0));
        }
        return report;
    }
}
