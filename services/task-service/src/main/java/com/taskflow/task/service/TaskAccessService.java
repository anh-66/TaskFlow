package com.taskflow.task.service;

import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.dto.ProjectAccessResponse;
import com.taskflow.task.entity.Task;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.exception.ResourceNotFoundException;
import com.taskflow.task.client.ProjectClient;
import com.taskflow.common.exception.ServiceUnavailableException;
import com.taskflow.task.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Mot trong duy nhat chua logic quyen cua Task Service.
 * Tat ca kiem tra truy cap task/project duoc goi thong qua lop nay de dam bao thuan nhat.
 *
 * <p>Quyen:
 * <ul>
 *   <li>Truy cap project: phai co orgRole VA (la ORGANIZATION_OWNER HOAC co projectRole).</li>
 *   <li>Quan ly project: PROJECT_MANAGER HOAC ORGANIZATION_OWNER.</li>
 * </ul>
 */
@Service
public class TaskAccessService {

    private final TaskRepository taskRepository;
    private final ProjectClient projectClient;

    public TaskAccessService(TaskRepository taskRepository, ProjectClient projectClient) {
        this.taskRepository = taskRepository;
        this.projectClient = projectClient;
    }

    /**
     * Kiem tra user co quyen truy cap project khong.
     *
     * @param projectId ma project
     * @param userId    ma user
     * @return ProjectAccess {organizationId, projectStatus, orgRole, projectRole}
     * @throws ResourceNotFoundException neu project khong ton tai (404)
     * @throws AccessDeniedException     neu user khong co quyen (403)
     */
    @Transactional(readOnly = true)
    public ProjectAccess requireProjectAccess(String projectId, UUID userId) {
        ProjectAccessResponse response;
        try {
            response = projectClient.getAccess(UUID.fromString(projectId), userId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Project not found: " + projectId));
        } catch (feign.RetryableException exception) {
            throw new ServiceUnavailableException("Project service is unavailable", exception);
        }

        String orgRole = response.orgRole();
        String projectRole = response.projectRole();

        // Phai co orgRole va (la chu tu hoac co vai tro trong project)
        if (orgRole == null
                || (!"ORGANIZATION_OWNER".equals(orgRole) && projectRole == null)) {
            throw new AccessDeniedException(
                    "Access denied to project: " + projectId + " for user: " + userId);
        }

        return new ProjectAccess(
                response.organizationId(),
                response.projectStatus(),
                response.orgRole(),
                response.projectRole()
        );
    }

    /**
     * Kiem tra access co quyen quan ly project khong.
     * Quan ly neu la PROJECT_MANAGER hoac ORGANIZATION_OWNER.
     */
    public boolean canManage(ProjectAccess access) {
        if (access == null) {
            return false;
        }
        return "PROJECT_MANAGER".equals(access.projectRole())
                || "ORGANIZATION_OWNER".equals(access.orgRole());
    }

    /**
     * Buoc phai co quyen quan ly, nguoc lai nhem 403.
     */
    public void requireManage(ProjectAccess access) {
        if (!canManage(access)) {
            throw new AccessDeniedException("Manage access required");
        }
    }

    /**
     * Kiem tra user co quyen truy cap task khong.
     * Lay task bang taskId -> lay projectId -> goi requireProjectAccess.
     *
     * @param taskId  ma task
     * @param userId  ma user
     * @return ProjectAccess cua project chua task
     * @throws ResourceNotFoundException neu task khong ton tai (404)
     * @throws AccessDeniedException     neu user khong co quyen (403)
     */
    @Transactional(readOnly = true)
    public ProjectAccess requireTaskAccess(String taskId, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Task not found: " + taskId));
        ProjectAccess access = requireProjectAccess(task.getProjectId(), userId);
        boolean isAssignee = task.getAssignees().stream()
                .anyMatch(assignee -> userId.toString().equals(assignee.getUserId()));

        if (!canManage(access) && !isAssignee) {
            throw new AccessDeniedException(
                    "Access denied to task: " + taskId + " for user: " + userId);
        }

        return access;
    }
}
