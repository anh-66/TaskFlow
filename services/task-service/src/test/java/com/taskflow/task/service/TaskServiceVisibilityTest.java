package com.taskflow.task.service;

import com.taskflow.task.dto.BoardTaskResponse;
import com.taskflow.task.dto.ProjectAccess;
import com.taskflow.task.entity.Task;
import com.taskflow.task.entity.TaskAssignee;
import com.taskflow.task.entity.TaskPriority;
import com.taskflow.task.entity.TaskStatus;
import com.taskflow.task.entity.WorkflowColumn;
import com.taskflow.task.mapper.TaskMapper;
import com.taskflow.task.repository.TaskRepository;
import com.taskflow.task.repository.TaskStatusHistoryRepository;
import com.taskflow.task.repository.WorkflowColumnRepository;
import com.taskflow.task.client.NotificationClient;
import com.taskflow.task.client.ProjectClient;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceVisibilityTest {

    private static final String PROJECT_ID = "11111111-1111-1111-1111-111111111111";
    private static final UUID MEMBER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID OTHER_MEMBER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");

    @Mock private TaskRepository taskRepository;
    @Mock private TaskMapper taskMapper;
    @Mock private TaskAccessService taskAccessService;
    @Mock private ProjectClient projectClient;
    @Mock private NotificationClient notificationClient;
    @Mock private WorkflowColumnService workflowColumnService;
    @Mock private WorkflowColumnRepository workflowColumnRepository;
    @Mock private TaskStatusHistoryRepository taskStatusHistoryRepository;

    @InjectMocks
    private TaskService taskService;

    @Test
    void memberTaskListAlwaysFiltersToCurrentUserEvenWhenAnotherAssigneeIsRequested() {
        Pageable pageable = PageRequest.of(0, 20);
        ProjectAccess access = new ProjectAccess(null, "ACTIVE", "MEMBER", "MEMBER");
        when(taskAccessService.requireProjectAccess(PROJECT_ID, MEMBER_ID)).thenReturn(access);
        when(taskRepository.findByProjectIdWithFilters(
                PROJECT_ID, null, MEMBER_ID.toString(), pageable))
                .thenReturn(new PageImpl<Task>(List.of(), pageable, 0));

        taskService.getTasksInProject(PROJECT_ID, MEMBER_ID, null, OTHER_MEMBER_ID, pageable);

        verify(taskRepository).findByProjectIdWithFilters(
                PROJECT_ID, null, MEMBER_ID.toString(), pageable);
    }

    @Test
    void memberBoardContainsOnlyTasksAssignedToCurrentUser() {
        Task ownTask = makeTask("44444444-4444-4444-4444-444444444444", "Own task");
        ownTask.addAssignee(new TaskAssignee("assignment-own", ownTask, MEMBER_ID.toString()));
        Task otherTask = makeTask("55555555-5555-5555-5555-555555555555", "Other member task");
        otherTask.addAssignee(new TaskAssignee(
                "assignment-other", otherTask, OTHER_MEMBER_ID.toString()));
        Task unassignedTask = makeTask("66666666-6666-6666-6666-666666666666", "Unassigned task");

        ProjectAccess access = new ProjectAccess(null, "ACTIVE", "MEMBER", "MEMBER");
        when(taskAccessService.requireProjectAccess(PROJECT_ID, MEMBER_ID)).thenReturn(access);
        when(workflowColumnRepository.findByProjectIdOrderByPositionAsc(PROJECT_ID))
                .thenReturn(List.of(new WorkflowColumn("column-1", PROJECT_ID, "TODO", "To do", 0, false)));
        when(taskRepository.findByProjectIdWithAssigneesOrderByPositionAsc(PROJECT_ID))
                .thenReturn(List.of(ownTask, otherTask, unassignedTask));
        when(taskMapper.toBoardTaskResponse(ownTask)).thenReturn(
                new BoardTaskResponse(UUID.fromString(ownTask.getId()), ownTask.getTitle(),
                        TaskPriority.MEDIUM, null, List.of(MEMBER_ID), 1L));

        var board = taskService.getProjectBoard(PROJECT_ID, MEMBER_ID);

        assertThat(board.columns()).hasSize(1);
        assertThat(board.columns().getFirst().tasks())
                .extracting(BoardTaskResponse::title)
                .containsExactly("Own task");
        verify(taskMapper).toBoardTaskResponse(ownTask);
        verify(taskMapper, never()).toBoardTaskResponse(otherTask);
        verify(taskMapper, never()).toBoardTaskResponse(unassignedTask);
    }

    private static Task makeTask(String id, String title) {
        return new Task(
                id,
                PROJECT_ID,
                title,
                null,
                TaskStatus.TODO,
                TaskPriority.MEDIUM,
                null,
                null,
                1.0,
                MEMBER_ID.toString());
    }
}
