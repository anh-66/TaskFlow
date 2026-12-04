import { apiClient } from "./client";
import type { TaskActivity, TaskAttachment, TaskComment } from "../types";

export const collaborationApi = {
  listComments: async (taskId: string): Promise<TaskComment[]> => {
    const res = await apiClient.get<TaskComment[]>(`/tasks/${taskId}/comments`);
    return res.data;
  },

  createComment: async (
    taskId: string,
    payload: {
      content: string;
      parentCommentId?: string | null;
      mentionedUserIds?: string[];
      projectId?: string;
    }
  ): Promise<TaskComment> => {
    const res = await apiClient.post<TaskComment>(
      `/tasks/${taskId}/comments`,
      payload
    );
    return res.data;
  },

  updateComment: async (
    commentId: string,
    payload: { content: string }
  ): Promise<TaskComment> => {
    const res = await apiClient.put<TaskComment>(
      `/comments/${commentId}`,
      payload
    );
    return res.data;
  },

  deleteComment: async (commentId: string): Promise<void> => {
    await apiClient.delete(`/comments/${commentId}`);
  },

  listAttachments: async (taskId: string): Promise<TaskAttachment[]> => {
    const res = await apiClient.get<TaskAttachment[]>(
      `/tasks/${taskId}/attachments`
    );
    return res.data;
  },

  uploadAttachment: async (
    taskId: string,
    file: File
  ): Promise<TaskAttachment> => {
    const formData = new FormData();
    formData.append("file", file);
    const res = await apiClient.post<TaskAttachment>(
      `/tasks/${taskId}/attachments`,
      formData,
      { headers: { "Content-Type": "multipart/form-data" } }
    );
    return res.data;
  },

  downloadAttachment: async (
    attachmentId: string,
    fileName: string
  ): Promise<void> => {
    const res = await apiClient.get<Blob>(
      `/attachments/${attachmentId}/download`,
      { responseType: "blob" }
    );
    const url = window.URL.createObjectURL(res.data);
    const link = document.createElement("a");
    link.href = url;
    link.download = fileName;
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  },

  deleteAttachment: async (attachmentId: string): Promise<void> => {
    await apiClient.delete(`/attachments/${attachmentId}`);
  },

  listActivities: async (taskId: string): Promise<TaskActivity[]> => {
    const res = await apiClient.get<TaskActivity[]>(
      `/tasks/${taskId}/activities`
    );
    return res.data;
  },
};
