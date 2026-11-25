import { apiClient } from "./client";
import type { BoardResponse, MoveTaskDto, TaskResponse } from "../types";

export const taskApi = {
  getBoard: async (projectId: string): Promise<BoardResponse> => {
    const res = await apiClient.get<BoardResponse>(
      `/projects/${projectId}/board`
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
};
