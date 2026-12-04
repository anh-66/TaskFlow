import { apiClient } from "./client";

export interface AppNotification {
  id: string;
  type:
    | "TASK_ASSIGNED"
    | "DIRECT_MESSAGE"
    | "PROJECT_MEMBER_ADDED"
    | "TASK_STATUS_CHANGED"
    | "COMMENT_MENTION"
    | "TASK_DUE_SOON"
    | string;
  taskId?: string | null;
  taskName?: string | null;
  projectId?: string | null;
  organizationId?: string | null;
  createdAt: string;
  readAt?: string | null;
  conversationId?: string | null;
  senderUserId?: string | null;
  message?: string | null;
}

export const notificationApi = {
  list: async (): Promise<AppNotification[]> => {
    const response = await apiClient.get<AppNotification[]>("/notifications");
    return response.data;
  },
  markAsRead: async (notificationId: string): Promise<void> => {
    await apiClient.patch(`/notifications/${notificationId}/read`);
  },
};
