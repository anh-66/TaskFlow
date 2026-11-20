package com.taskflow.task.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * Cot luong viec (kanban column) cua mot project (bang workflow_columns o task_db).
 * project_id chi luu id (tham chieu project_service, KHONG FK khoang database).
 */
@Entity
@Table(name = "workflow_columns")
public class WorkflowColumn {

    @Id
    @Column(name = "id", length = 36, columnDefinition = "CHAR(36)")
    private String id;

    @Column(name = "project_id", length = 36, columnDefinition = "CHAR(36)")
    private String projectId;

    @Column(name = "code", length = 20, nullable = false)
    private String code;

    @Column(name = "name", length = 50, nullable = false)
    private String name;

    @Column(name = "position", nullable = false)
    private Integer position;

    @Column(name = "is_done", nullable = false)
    private Boolean isDone;

    protected WorkflowColumn() {
    }

    public WorkflowColumn(String id, String projectId, String code, String name, Integer position, Boolean isDone) {
        this.id = id;
        this.projectId = projectId;
        this.code = code;
        this.name = name;
        this.position = position;
        this.isDone = isDone != null ? isDone : false;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public Boolean getIsDone() {
        return isDone;
    }

    public void setIsDone(Boolean isDone) {
        this.isDone = isDone;
    }
}
