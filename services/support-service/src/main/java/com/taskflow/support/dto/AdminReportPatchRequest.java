package com.taskflow.support.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.taskflow.support.entity.ReportStatus;

import java.util.UUID;

public class AdminReportPatchRequest {
    private ReportStatus status;
    private UUID assignedAdminId;
    private String resolutionNote;
    private boolean statusSpecified;
    private boolean assignedAdminIdSpecified;
    private boolean resolutionNoteSpecified;

    public ReportStatus getStatus() { return status; }
    @JsonSetter("status")
    public void setStatus(ReportStatus status) {
        this.status = status;
        this.statusSpecified = true;
    }

    public UUID getAssignedAdminId() { return assignedAdminId; }
    @JsonSetter("assignedAdminId")
    public void setAssignedAdminId(UUID assignedAdminId) {
        this.assignedAdminId = assignedAdminId;
        this.assignedAdminIdSpecified = true;
    }

    public String getResolutionNote() { return resolutionNote; }
    @JsonSetter("resolutionNote")
    public void setResolutionNote(String resolutionNote) {
        this.resolutionNote = resolutionNote;
        this.resolutionNoteSpecified = true;
    }

    public boolean isStatusSpecified() { return statusSpecified; }
    public boolean isAssignedAdminIdSpecified() { return assignedAdminIdSpecified; }
    public boolean isResolutionNoteSpecified() { return resolutionNoteSpecified; }
}
