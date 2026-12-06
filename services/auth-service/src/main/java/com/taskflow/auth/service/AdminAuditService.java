package com.taskflow.auth.service;

import com.taskflow.auth.dto.AdminAuditLogResponse;
import com.taskflow.auth.entity.AdminAuditLog;
import com.taskflow.auth.repository.AdminAuditLogRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

@Service
public class AdminAuditService {
    private final AdminAuditLogRepository repository;

    public AdminAuditService(AdminAuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public AdminAuditLog record(UUID adminId, String action, String targetType, UUID targetId, String details) {
        AdminAuditLog log = new AdminAuditLog();
        log.setAdminUserId(adminId);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetails(details);
        return repository.save(log);
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditLogResponse> find(
            UUID adminUserId,
            String action,
            String targetType,
            LocalDate createdFrom,
            LocalDate createdTo,
            int page,
            int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Specification<AdminAuditLog> spec = (root, query, cb) -> cb.conjunction();
        if (adminUserId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("adminUserId"), adminUserId));
        }
        if (action != null && !action.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("action"), action));
        }
        if (targetType != null && !targetType.isBlank()) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("targetType"), targetType));
        }
        if (createdFrom != null) {
            spec = spec.and((root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("createdAt"), createdFrom.atStartOfDay()));
        }
        if (createdTo != null) {
            spec = spec.and((root, query, cb) ->
                    cb.lessThan(root.get("createdAt"), createdTo.plusDays(1).atStartOfDay()));
        }
        Page<AdminAuditLog> logs = repository.findAll(spec, pageable);
        return logs.map(AdminAuditLogResponse::from);
    }
}
