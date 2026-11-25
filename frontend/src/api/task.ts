import { apiClient } from "./client";
import type { BoardResponse } from "../types";

export const taskApi = {
  getBoard: async (projectId: string): Promise<BoardResponse> => {
    const res = await apiClient.get<BoardResponse>(
      `/projects/${projectId}/board`
    );
    return res.data;
  },
};
