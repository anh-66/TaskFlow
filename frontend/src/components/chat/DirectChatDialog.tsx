import { useState, type FC, type FormEvent } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { chatApi } from "../../api/chat";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { useLanguage } from "../../i18n/LanguageContext";

interface DirectChatDialogProps {
  otherUserId: string;
  otherUserName: string;
  onClose: () => void;
}

export const DirectChatDialog: FC<DirectChatDialogProps> = ({
  otherUserId,
  otherUserName,
  onClose,
}) => {
  const { language, text } = useLanguage();
  const currentUserId = useAuthStore((state) => state.user?.id);
  const queryClient = useQueryClient();
  const [content, setContent] = useState("");

  const conversationQuery = useQuery({
    queryKey: ["directConversation", otherUserId],
    queryFn: () => chatApi.getOrCreateDirectConversation(otherUserId),
  });
  const conversationId = conversationQuery.data?.id;

  const messagesQuery = useQuery({
    queryKey: ["directMessages", conversationId],
    queryFn: () => chatApi.listMessages(conversationId!),
    enabled: Boolean(conversationId),
    refetchInterval: 3000,
  });

  const sendMessageMutation = useMutation({
    mutationFn: () => chatApi.sendMessage(conversationId!, content.trim()),
    onSuccess: async () => {
      setContent("");
      await queryClient.invalidateQueries({
        queryKey: ["directMessages", conversationId],
      });
    },
  });

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (content.trim() && conversationId && !sendMessageMutation.isPending) {
      sendMessageMutation.mutate();
    }
  };

  const loadError = conversationQuery.error ?? messagesQuery.error;
  const loadErrorDetails = loadError ? normalizeError(loadError) : null;

  return (
    <div
      className="fixed inset-0 z-[70] flex items-center justify-center bg-black/40 p-4"
      onMouseDown={(event) => {
        if (event.target === event.currentTarget) onClose();
      }}
    >
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="direct-chat-title"
        className="flex max-h-[min(80vh,42rem)] w-full max-w-lg flex-col overflow-hidden rounded-xl bg-white shadow-2xl"
      >
        <header className="flex items-center justify-between border-b border-gray-200 px-5 py-4">
          <div className="flex min-w-0 items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-blue-100 font-semibold text-blue-800">
              {otherUserName.charAt(0).toUpperCase()}
            </div>
            <div className="min-w-0">
              <h2 id="direct-chat-title" className="truncate font-semibold text-gray-900">
                {otherUserName}
              </h2>
              <p className="text-xs text-gray-500">{text("Cuộc trò chuyện riêng", "Direct message")}</p>
            </div>
          </div>
          <button
            type="button"
            aria-label={text("Đóng cuộc trò chuyện", "Close conversation")}
            onClick={onClose}
            className="rounded-md p-2 text-gray-500 hover:bg-gray-100"
          >
            ×
          </button>
        </header>

        <div className="min-h-56 flex-1 space-y-3 overflow-y-auto bg-gray-50 px-4 py-4">
          {(conversationQuery.isLoading || messagesQuery.isLoading) && (
            <p className="text-center text-sm text-gray-500">{text("Đang tải tin nhắn...", "Loading messages...")}</p>
          )}
          {loadError && (
            <div className="flex flex-col items-center gap-2 text-center">
              <p role="alert" className="text-sm text-red-600">
                {loadErrorDetails?.status === 404
                  ? text("Không tìm thấy API chat (404). Hãy thử tải lại.", "Chat API not found (404). Try again.")
                  : language === "vi" ? loadErrorDetails?.message || "Không thể tải cuộc trò chuyện." : "Could not load the conversation."}
              </p>
              <button
                type="button"
                onClick={() => {
                  if (conversationQuery.error) {
                    void conversationQuery.refetch();
                  } else {
                    void messagesQuery.refetch();
                  }
                }}
                disabled={conversationQuery.isFetching || messagesQuery.isFetching}
                className="rounded-md px-3 py-1 text-sm font-medium text-blue-800 hover:bg-blue-50 disabled:opacity-50"
              >
                {text("Thử lại", "Try again")}
              </button>
            </div>
          )}
          {!loadError && messagesQuery.data?.length === 0 && (
            <p className="py-8 text-center text-sm text-gray-500">
              {text("Hãy gửi tin nhắn đầu tiên cho", "Send the first message to")} {otherUserName}.
            </p>
          )}
          {messagesQuery.data?.map((message) => {
            const isOwnMessage = message.senderUserId === currentUserId;
            return (
              <div
                key={message.id}
                className={`flex ${isOwnMessage ? "justify-end" : "justify-start"}`}
              >
                <div
                  className={`max-w-[85%] rounded-2xl px-3.5 py-2 ${
                    isOwnMessage
                      ? "rounded-br-sm bg-blue-700 text-white"
                      : "rounded-bl-sm bg-white text-gray-800 shadow-sm"
                  }`}
                >
                  <p className="whitespace-pre-wrap break-words text-sm">{message.content}</p>
                  <time className={`mt-1 block text-right text-[10px] ${
                    isOwnMessage ? "text-blue-100" : "text-gray-400"
                  }`}>
                    {new Date(message.createdAt).toLocaleTimeString(language === "vi" ? "vi-VN" : "en-US", {
                      hour: "2-digit",
                      minute: "2-digit",
                    })}
                  </time>
                </div>
              </div>
            );
          })}
        </div>

        <form onSubmit={handleSubmit} className="flex items-end gap-2 border-t border-gray-200 p-3">
          <label htmlFor="direct-chat-message" className="sr-only">
            {text("Tin nhắn", "Message")}
          </label>
          <textarea
            id="direct-chat-message"
            value={content}
            onChange={(event) => setContent(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter" && !event.shiftKey) {
                event.preventDefault();
                event.currentTarget.form?.requestSubmit();
              }
            }}
            maxLength={4000}
            rows={2}
            placeholder={text("Nhập tin nhắn...", "Write a message...")}
            disabled={sendMessageMutation.isPending}
            className="max-h-32 min-h-11 flex-1 resize-y rounded-lg border border-gray-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600 disabled:bg-gray-100"
          />
          <button
            type="submit"
            disabled={!content.trim() || !conversationId || sendMessageMutation.isPending}
            className="rounded-lg bg-blue-700 px-4 py-2.5 text-sm font-medium text-white hover:bg-blue-800 disabled:cursor-not-allowed disabled:opacity-50"
          >
            {text("Gửi", "Send")}
          </button>
        </form>
        {sendMessageMutation.error && (
          <p role="alert" className="px-4 pb-3 text-sm text-red-600">
            {language === "vi" ? normalizeError(sendMessageMutation.error).message || "Không thể gửi tin nhắn." : "Could not send the message."}
          </p>
        )}
      </section>
    </div>
  );
};
