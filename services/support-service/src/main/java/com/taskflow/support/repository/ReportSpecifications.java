package com.taskflow.support.repository;

import com.taskflow.support.entity.Report;
import com.taskflow.support.entity.ReportStatus;
import com.taskflow.support.entity.ReportType;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

public final class ReportSpecifications {
    private ReportSpecifications() {
    }

    public static Specification<Report> adminFilters(
            ReportStatus status,
            ReportType type,
            LocalDate createdFrom,
            LocalDate createdTo,
            String titleQuery,
            UUID assignedAdminId) {
        return (root, query, builder) -> {
            var predicates = builder.conjunction();
            if (status != null) {
                predicates = builder.and(predicates, builder.equal(root.get("status"), status));
            }
            if (type != null) {
                predicates = builder.and(predicates, builder.equal(root.get("type"), type));
            }
            if (createdFrom != null) {
                predicates = builder.and(predicates,
                        builder.greaterThanOrEqualTo(root.get("createdAt"), createdFrom.atStartOfDay()));
            }
            if (createdTo != null) {
                predicates = builder.and(predicates,
                        builder.lessThan(root.get("createdAt"), createdTo.plusDays(1).atStartOfDay()));
            }
            if (titleQuery != null && !titleQuery.isBlank()) {
                String escaped = escapeLike(titleQuery.toLowerCase(Locale.ROOT));
                predicates = builder.and(predicates,
                        builder.like(builder.lower(root.get("title")), "%" + escaped + "%", '\\'));
            }
            if (assignedAdminId != null) {
                predicates = builder.and(predicates,
                        builder.equal(root.get("assignedAdminId"), assignedAdminId));
            }
            return predicates;
        };
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
