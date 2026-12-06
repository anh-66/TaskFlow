package com.taskflow.support.controller;

import com.taskflow.common.security.CurrentUser;
import com.taskflow.support.dto.AdminCommentRequest;
import com.taskflow.support.dto.AdminReportDetailsResponse;
import com.taskflow.support.dto.AdminReportListResponse;
import com.taskflow.support.dto.AdminReportPatchRequest;
import com.taskflow.support.dto.ReportCommentResponse;
import com.taskflow.support.dto.ReportSummaryResponse;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import com.taskflow.support.service.AdminReportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/reports")
@Tag(name = "Admin", description = "Support report administration")
public class AdminReportController {
    private final AdminReportService adminReportService;

    public AdminReportController(AdminReportService adminReportService) {
        this.adminReportService = adminReportService;
    }

    @GetMapping
    public Page<AdminReportListResponse> list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) ReportType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(required = false, name = "q") String query,
            @RequestParam(required = false) UUID assignedAdminId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sort) {
        return adminReportService.search(
                        status, type, createdFrom, createdTo, query, assignedAdminId, page, size, sort)
                .map(AdminReportListResponse::from);
    }

    @GetMapping("/{id}")
    public AdminReportDetailsResponse details(@PathVariable UUID id) {
        return adminReportService.details(id);
    }

    @PatchMapping("/{id}")
    public ReportSummaryResponse update(
            @PathVariable UUID id, @RequestBody AdminReportPatchRequest request) {
        return ReportSummaryResponse.from(adminReportService.update(CurrentUser.userId(), id, request));
    }

    @PostMapping("/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ReportCommentResponse addComment(
            @PathVariable UUID id, @Valid @RequestBody AdminCommentRequest request) {
        return adminReportService.addComment(CurrentUser.userId(), id, request);
    }
}
