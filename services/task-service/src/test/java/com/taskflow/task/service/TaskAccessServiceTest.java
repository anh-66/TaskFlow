package com.taskflow.task.service;

import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.dto.ProjectAccessResponse;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.client.ProjectClient;
import com.taskflow.task.exception.AccessDeniedException;
import com.taskflow.task.exception.ResourceNotFoundException;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.common.exception.ServiceUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * Test TaskAccessService (logic quyen duy nhat cua Task Service) voi Mockito.
 */
@ExtendWith(org.mockito.junit.jupiter.MockitoExtension.class)
class TaskAccessServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ProjectClient projectClient;

    @InjectMocks
    private TaskAccessService taskAccessService;

    private static final String PROJECT_ID = "11111111-1111-1111-1111-111111111111";
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID ORG_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Test
    @DisplayName("requireProjectAccess ORGANIZATION_OWNER -> tra ve ProjectAccess")
    void requireProjectAccess_orgOwner_returnsAccess() {
        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", "ORGANIZATION_OWNER", null
        );
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        ProjectAccess access = taskAccessService.requireProjectAccess(PROJECT_ID, USER_ID);

        assertThat(access.organizationId()).isEqualTo(ORG_ID);
        assertThat(access.projectStatus()).isEqualTo("ACTIVE");
        assertThat(access.orgRole()).isEqualTo("ORGANIZATION_OWNER");
        assertThat(access.projectRole()).isNull();
    }

    @Test
    @DisplayName("requireProjectAccess PROJECT_MANAGER -> tra ve ProjectAccess")
    void requireProjectAccess_projectManager_returnsAccess() {
        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", "MEMBER", "PROJECT_MANAGER"
        );
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        ProjectAccess access = taskAccessService.requireProjectAccess(PROJECT_ID, USER_ID);

        assertThat(access.projectRole()).isEqualTo("PROJECT_MANAGER");
    }

    @Test
    @DisplayName("requireProjectAccess org member nhung khong co project role -> 403")
    void requireProjectAccess_orgMemberNoProjectRole_throws403() {
        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", "MEMBER", null
        );
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        assertThatThrownBy(() -> taskAccessService.requireProjectAccess(PROJECT_ID, USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireProjectAccess khong co orgRole -> 403")
    void requireProjectAccess_noOrgRole_throws403() {
        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", null, null
        );
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        assertThatThrownBy(() -> taskAccessService.requireProjectAccess(PROJECT_ID, USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireProjectAccess project khong ton tai -> 404")
    void requireProjectAccess_projectNotFound_throws404() {
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskAccessService.requireProjectAccess(PROJECT_ID, USER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("canManage PROJECT_MANAGER -> true")
    void canManage_projectManager_returnsTrue() {
        ProjectAccess access = new ProjectAccess(ORG_ID, "ACTIVE", "MEMBER", "PROJECT_MANAGER");
        assertThat(taskAccessService.canManage(access)).isTrue();
    }

    @Test
    @DisplayName("canManage ORGANIZATION_OWNER -> true")
    void canManage_orgOwner_returnsTrue() {
        ProjectAccess access = new ProjectAccess(ORG_ID, "ACTIVE", "ORGANIZATION_OWNER", null);
        assertThat(taskAccessService.canManage(access)).isTrue();
    }

    @Test
    @DisplayName("canManage MEMBER -> false")
    void canManage_member_returnsFalse() {
        ProjectAccess access = new ProjectAccess(ORG_ID, "ACTIVE", "MEMBER", "MEMBER");
        assertThat(taskAccessService.canManage(access)).isFalse();
    }

    @Test
    @DisplayName("canManage null -> false")
    void canManage_null_returnsFalse() {
        assertThat(taskAccessService.canManage(null)).isFalse();
    }

    @Test
    @DisplayName("requireManage PROJECT_MANAGER -> khong ngoai le")
    void requireManage_projectManager_noException() {
        ProjectAccess access = new ProjectAccess(ORG_ID, "ACTIVE", "MEMBER", "PROJECT_MANAGER");
        taskAccessService.requireManage(access);
    }

    @Test
    @DisplayName("requireManage MEMBER -> 403")
    void requireManage_member_throws403() {
        ProjectAccess access = new ProjectAccess(ORG_ID, "ACTIVE", "MEMBER", "MEMBER");
        assertThatThrownBy(() -> taskAccessService.requireManage(access))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("requireTaskAccess lay task -> projectId -> requireProjectAccess")
    void requireTaskAccess_delegatesToRequireProjectAccess() {
        Task task = new Task(
                "task-1", PROJECT_ID, "Test Task", null,
                TaskStatus.TODO, TaskPriority.MEDIUM, null, null, 1.0, "user-1"
        );

        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", "ORGANIZATION_OWNER", null
        );

        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        ProjectAccess access = taskAccessService.requireTaskAccess("task-1", USER_ID);

        assertThat(access.projectStatus()).isEqualTo("ACTIVE");
        verify(projectClient).getAccess(UUID.fromString(PROJECT_ID), USER_ID);
    }

    @Test
    @DisplayName("requireTaskAccess task khong ton tai -> 404")
    void requireTaskAccess_taskNotFound_throws404() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> taskAccessService.requireTaskAccess("task-1", USER_ID))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("requireTaskAccess MEMBER duoc xem task duoc giao cho minh")
    void requireTaskAccess_memberAssignedTask_returnsAccess() {
        Task task = new Task(
                "task-1", PROJECT_ID, "Assigned Task", null,
                TaskStatus.TODO, TaskPriority.MEDIUM, null, null, 1.0, "user-1"
        );
        task.addAssignee(new TaskAssignee("assignment-1", task, USER_ID.toString()));
        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", "MEMBER", "MEMBER"
        );
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        ProjectAccess access = taskAccessService.requireTaskAccess("task-1", USER_ID);

        assertThat(access.projectRole()).isEqualTo("MEMBER");
    }

    @Test
    @DisplayName("requireTaskAccess MEMBER khong duoc xem task giao cho thanh vien khac")
    void requireTaskAccess_memberOtherTask_throws403() {
        Task task = new Task(
                "task-1", PROJECT_ID, "Other Member Task", null,
                TaskStatus.TODO, TaskPriority.MEDIUM, null, null, 1.0, "user-1"
        );
        task.addAssignee(new TaskAssignee(
                "assignment-1", task, "44444444-4444-4444-4444-444444444444"
        ));
        ProjectAccessResponse response = new ProjectAccessResponse(
                UUID.fromString(PROJECT_ID), ORG_ID, "ACTIVE", "MEMBER", "MEMBER"
        );
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenReturn(Optional.of(response));

        assertThatThrownBy(() -> taskAccessService.requireTaskAccess("task-1", USER_ID))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Project Servicechet -> ServiceUnavailableException (503)")
    void requireProjectAccess_projectServiceDown_throws503() {
        when(projectClient.getAccess(UUID.fromString(PROJECT_ID), USER_ID))
                .thenThrow(new ServiceUnavailableException("Project service is unavailable"));

        assertThatThrownBy(() -> taskAccessService.requireProjectAccess(PROJECT_ID, USER_ID))
                .isInstanceOf(ServiceUnavailableException.class);
    }
}
