import { apiClient } from "./client";

export interface DirectConversation {
  id: string;
  otherUserId: string;
  createdAt: string;
}

export interface DirectMessage {
  id: string;
  conversationId: string;
  senderUserId: string;
  content: string;
  createdAt: string;
}

export const chatApi = {
  getOrCreateDirectConversation: async (
    otherUserId: string
  ): Promise<DirectConversation> => {
    const response = await apiClient.post<DirectConversation>(
      `/conversations/direct/${otherUserId}`
    );
    return response.data;
  },
  listMessages: async (conversationId: string): Promise<DirectMessage[]> => {
    const response = await apiClient.get<DirectMessage[]>(
      `/conversations/${conversationId}/messages`
    );
    return response.data;
  },
  sendMessage: async (
    conversationId: string,
    content: string
  ): Promise<DirectMessage> => {
    const response = await apiClient.post<DirectMessage>(
      `/conversations/${conversationId}/messages`,
      { content }
    );
    return response.data;
  },
};
