package com.taskflow.support.repository;

import com.taskflow.support.SupportServiceApplication;
import com.taskflow.support.entity.AuthorType;
import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportComment;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "taskflow.security.enabled=false",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
@Import(ReportStatsRepository.class)
class ReportRepositoryIntegrationTest {
    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("support_test")
            .withUsername("support")
            .withPassword("support");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private ReportRepository reportRepository;

    @Autowired
    private ReportCommentRepository commentRepository;

    @Autowired
    private ReportStatsRepository reportStatsRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanDatabase() {
        commentRepository.deleteAll();
        reportRepository.deleteAll();
    }

    @Test
    void queriesReportsByReporterAndStatusAndCountsRecentReports() {
        UUID reporter = UUID.randomUUID();
        Report open = createReport(reporter, ReportStatus.OPEN);
        Report resolved = createReport(reporter, ReportStatus.RESOLVED);
        java.time.LocalDateTime now = java.time.LocalDateTime.now(java.time.Clock.systemUTC());
        open.setCreatedAt(now.minusHours(1));
        resolved.setCreatedAt(now);
        reportRepository.save(open);
        reportRepository.save(resolved);
        reportRepository.flush();

        assertThat(reportRepository.findByReporterUserIdOrderByCreatedAtDesc(reporter,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                .extracting(Report::getStatus)
                .containsExactly(ReportStatus.RESOLVED, ReportStatus.OPEN);
        assertThat(reportRepository.findByReporterUserIdAndStatusOrderByCreatedAtDesc(
                reporter, ReportStatus.RESOLVED,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                .containsExactly(resolved);
        assertThat(reportRepository.countByReporterUserIdAndCreatedAtGreaterThanEqual(
                reporter, open.getCreatedAt().minusMinutes(1))).isEqualTo(2);
        assertThat(reportRepository.countByStatus(ReportStatus.OPEN)).isEqualTo(1);
        assertThat(reportRepository.countByType(ReportType.BUG)).isEqualTo(2);
    }

    @Test
    void returnsPublicCommentsSeparatelyFromInternalComments() {
        Report report = reportRepository.save(createReport(UUID.randomUUID(), ReportStatus.OPEN));
        commentRepository.save(createComment(report, false));
        commentRepository.save(createComment(report, true));

        assertThat(commentRepository.findByReport_IdAndInternalFalseOrderByCreatedAtAsc(report.getId()))
                .hasSize(1)
                .allMatch(comment -> !comment.isInternal());
        assertThat(commentRepository.findByReport_IdOrderByCreatedAtAsc(report.getId()))
                .hasSize(2);
    }

    @Test
    void computesAggregateCountsAndResolutionAverageWithoutLoadingReports() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now(java.time.Clock.systemUTC());
        insertReport(ReportStatus.OPEN, ReportType.BUG, now.minusDays(9), null);
        insertReport(ReportStatus.OPEN, ReportType.FEEDBACK, now.minusDays(1), null);
        insertReport(ReportStatus.IN_PROGRESS, ReportType.ABUSE, now.minusDays(8), null);
        insertReport(ReportStatus.RESOLVED, ReportType.BUG, now.minusHours(24), now.minusHours(13));

        ReportStatsRepository.AggregateStats stats = reportStatsRepository.aggregate();

        assertThat(stats.total()).isEqualTo(4);
        assertThat(stats.byStatus())
                .containsEntry(ReportStatus.OPEN, 2L)
                .containsEntry(ReportStatus.IN_PROGRESS, 1L)
                .containsEntry(ReportStatus.RESOLVED, 1L)
                .containsEntry(ReportStatus.REJECTED, 0L);
        assertThat(stats.byType())
                .containsEntry(ReportType.BUG, 2L)
                .containsEntry(ReportType.FEEDBACK, 1L)
                .containsEntry(ReportType.ABUSE, 1L)
                .containsEntry(ReportType.OTHER, 0L);
        assertThat(stats.openOlderThan7Days()).isEqualTo(1);
        assertThat(stats.averageResolutionHours()).isEqualByComparingTo("11.0000");
        assertThat(stats.newLast7Days()).isEqualTo(2);
    }

    @Test
    void returnsZeroBucketsWhenThereAreNoReports() {
        ReportStatsRepository.AggregateStats stats = reportStatsRepository.aggregate();

        assertThat(stats.total()).isZero();
        assertThat(stats.averageResolutionHours()).isNull();
        assertThat(stats.byStatus()).containsOnlyKeys(ReportStatus.values());
        assertThat(stats.byType()).containsOnlyKeys(ReportType.values());
    }

    private void insertReport(
            ReportStatus status,
            ReportType type,
            java.time.LocalDateTime createdAt,
            java.time.LocalDateTime resolvedAt) {
        jdbcTemplate.update("""
                INSERT INTO reports
                    (id, reporter_user_id, type, title, description, status, created_at, updated_at, resolved_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                type.name(),
                "Report",
                "Description",
                status.name(),
                createdAt,
                createdAt,
                resolvedAt);
    }

    private Report createReport(UUID reporter, ReportStatus status) {
        Report report = new Report();
        report.setReporterUserId(reporter);
        report.setType(ReportType.BUG);
        report.setTitle("Report");
        report.setDescription("Description");
        report.setStatus(status);
        return report;
    }

    private ReportComment createComment(Report report, boolean internal) {
        ReportComment comment = new ReportComment();
        comment.setReport(report);
        comment.setAuthorUserId(UUID.randomUUID());
        comment.setAuthorType(AuthorType.ADMIN);
        comment.setContent("Comment");
        comment.setInternal(internal);
        return comment;
    }
}
