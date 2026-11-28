import { apiClient } from "./client";

export interface TaskNotification {
  id: string;
  type: string;
  taskId: string;
  taskName: string;
  projectId: string;
  organizationId: string;
  createdAt: string;
  readAt?: string | null;
}

export const notificationApi = {
  list: async (): Promise<TaskNotification[]> => {
    const response = await apiClient.get<TaskNotification[]>("/notifications");
    return response.data;
  },
  markAsRead: async (notificationId: string): Promise<void> => {
    await apiClient.patch(`/notifications/${notificationId}/read`);
  },
};
