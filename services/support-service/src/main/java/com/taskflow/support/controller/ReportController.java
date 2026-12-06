package com.taskflow.support.controller;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.support.dto.CreateCommentRequest;
import com.taskflow.support.dto.CreateReportRequest;
import com.taskflow.support.dto.ReportCommentResponse;
import com.taskflow.support.dto.ReportDetailsResponse;
import com.taskflow.support.dto.ReportSummaryResponse;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.service.ReportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Reports", description = "User-submitted support reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportSummaryResponse create(@Valid @RequestBody CreateReportRequest request) {
        return ReportSummaryResponse.from(reportService.create(CurrentUser.userId(), request));
    }

    @GetMapping
    public Page<ReportSummaryResponse> list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        validatePage(page, size);
        return reportService.listOwn(CurrentUser.userId(), status, page, size)
                .map(ReportSummaryResponse::from);
    }

    @GetMapping("/{id}")
    public ReportDetailsResponse get(@PathVariable UUID id) {
        return reportService.getOwn(CurrentUser.userId(), id);
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportCommentResponse addComment(
            @PathVariable UUID id, @Valid @RequestBody CreateCommentRequest request) {
        return reportService.addOwnComment(CurrentUser.userId(), id, request);
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
    }
}
