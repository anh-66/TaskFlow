CREATE TABLE reports (
    id CHAR(36) NOT NULL,
    reporter_user_id CHAR(36) NOT NULL,
    type VARCHAR(20) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    page_url VARCHAR(500) NULL,
    organization_id CHAR(36) NULL,
    project_id CHAR(36) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    assigned_admin_id CHAR(36) NULL,
    resolution_note TEXT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    resolved_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    INDEX idx_reports_status_created (status, created_at),
    INDEX idx_reports_reporter_created (reporter_user_id, created_at),
    INDEX idx_reports_type_status (type, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE report_comments (
    id CHAR(36) NOT NULL,
    report_id CHAR(36) NOT NULL,
    author_user_id CHAR(36) NOT NULL,
    author_type VARCHAR(10) NOT NULL,
    content TEXT NOT NULL,
    is_internal BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_report_comments_report_created (report_id, created_at),
    CONSTRAINT fk_report_comments_report
        FOREIGN KEY (report_id) REFERENCES reports (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE report_events (
    id CHAR(36) NOT NULL,
    report_id CHAR(36) NOT NULL,
    actor_user_id CHAR(36) NOT NULL,
    event_type VARCHAR(30) NOT NULL,
    old_value VARCHAR(100) NULL,
    new_value VARCHAR(100) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_report_events_report_created (report_id, created_at),
    CONSTRAINT fk_report_events_report
        FOREIGN KEY (report_id) REFERENCES reports (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
