package com.taskflow.auth.service;

import com.taskflow.auth.dto.AdminUserListResponse;
import com.taskflow.auth.entity.PlatformRole;
import com.taskflow.auth.entity.User;
import com.taskflow.auth.entity.UserStatus;
import com.taskflow.auth.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Locale;

@Service
public class AdminUserService {
    private final UserRepository userRepository;

    public AdminUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserListResponse> list(
            String q,
            UserStatus status,
            PlatformRole platformRole,
            LocalDate createdFrom,
            LocalDate createdTo,
            int page,
            int size,
            String sortField) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page must be non-negative and size must be between 1 and 100");
        }
        String property = switch (sortField == null ? "createdAt" : sortField) {
            case "createdAt" -> "createdAt";
            case "lastLoginAt" -> "lastLoginAt";
            case "email" -> "email";
            default -> throw new IllegalArgumentException("sort must be createdAt, lastLoginAt, or email");
        };
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, property));

        Specification<User> spec = (root, query, cb) -> cb.conjunction();
        if (q != null && !q.isBlank()) {
            String pattern = "%" + escapeLike(q.trim().toLowerCase(Locale.ROOT)) + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("email")), pattern, '\\'),
                    cb.like(cb.lower(root.get("fullName")), pattern, '\\')));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (platformRole != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("platformRole"), platformRole));
        }
        if (createdFrom != null) {
            spec = spec.and((root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("createdAt"), createdFrom.atStartOfDay()));
        }
        if (createdTo != null) {
            spec = spec.and((root, query, cb) ->
                    cb.lessThan(root.get("createdAt"), createdTo.plusDays(1).atStartOfDay()));
        }
        if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo)) {
            throw new IllegalArgumentException("createdFrom must not be after createdTo");
        }

        return userRepository.findAll(spec, pageable).map(AdminUserListResponse::from);
    }

    static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
