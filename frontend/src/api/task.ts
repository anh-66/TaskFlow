import { apiClient } from "./client";
import type {
  BoardResponse,
  CreateTaskDto,
  MoveTaskDto,
  PageResponse,
  TaskResponse,
  TaskStatusHistoryItem,
  UpdateTaskAssigneesDto,
  UpdateTaskDto,
  UpdateTaskStatusDto,
} from "../types";

export const taskApi = {
  listByProject: async (
    projectId: string,
    page = 0,
    size = 20
  ): Promise<PageResponse<TaskResponse>> => {
    const res = await apiClient.get<PageResponse<TaskResponse>>(
      `/projects/${projectId}/tasks`,
      { params: { page, size } }
    );
    return res.data;
  },
  getBoard: async (projectId: string): Promise<BoardResponse> => {
    const res = await apiClient.get<BoardResponse>(
      `/projects/${projectId}/board`
    );
    return res.data;
  },
  getTask: async (taskId: string): Promise<TaskResponse> => {
    const res = await apiClient.get<TaskResponse>(`/tasks/${taskId}`);
    return res.data;
  },
  createTask: async (dto: CreateTaskDto): Promise<TaskResponse> => {
    const res = await apiClient.post<TaskResponse>("/tasks", dto);
    return res.data;
  },
  updateTask: async (
    taskId: string,
    dto: UpdateTaskDto
  ): Promise<TaskResponse> => {
    const res = await apiClient.patch<TaskResponse>(`/tasks/${taskId}`, dto);
    return res.data;
  },
  updateTaskStatus: async (
    taskId: string,
    dto: UpdateTaskStatusDto
  ): Promise<TaskResponse> => {
    const res = await apiClient.patch<TaskResponse>(
      `/tasks/${taskId}/status`,
      dto
    );
    return res.data;
  },
  replaceAssignees: async (
    taskId: string,
    dto: UpdateTaskAssigneesDto
  ): Promise<TaskResponse> => {
    const res = await apiClient.put<TaskResponse>(
      `/tasks/${taskId}/assignees`,
      dto
    );
    return res.data;
  },
  moveTask: async (
    taskId: string,
    dto: MoveTaskDto
  ): Promise<TaskResponse> => {
    const res = await apiClient.patch<TaskResponse>(
      `/tasks/${taskId}/move`,
      dto
    );
    return res.data;
  },
  deleteTask: async (taskId: string): Promise<void> => {
    await apiClient.delete(`/tasks/${taskId}`);
  },
  getProjectHistory: async (
    projectId: string,
    page = 0,
    size = 20
  ): Promise<PageResponse<TaskStatusHistoryItem>> => {
    const res = await apiClient.get<PageResponse<TaskStatusHistoryItem>>(
      `/projects/${projectId}/history`,
      { params: { page, size } }
    );
    return res.data;
  },
};
