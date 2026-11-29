import { describe, expect, it, vi, beforeEach } from "vitest";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemberChatLauncher } from "./MemberChatLauncher";
import { chatApi } from "../../api/chat";

vi.mock("../../store/auth", () => ({
  useAuthStore: (selector: (state: { user: { id: string } }) => unknown) =>
    selector({ user: { id: "current-user" } }),
}));

vi.mock("../../api/chat", () => ({
  chatApi: {
    getOrCreateDirectConversation: vi.fn(),
    listMessages: vi.fn(),
    sendMessage: vi.fn(),
  },
}));

const renderLauncher = (userId = "other-user") => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemberChatLauncher userId={userId} displayName="Other User" />
    </QueryClientProvider>
  );
};

describe("MemberChatLauncher", () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(chatApi.getOrCreateDirectConversation).mockResolvedValue({
      id: "conversation-1",
      otherUserId: "other-user",
      createdAt: "2026-01-01T10:00:00",
    });
    vi.mocked(chatApi.listMessages).mockResolvedValue([]);
    vi.mocked(chatApi.sendMessage).mockResolvedValue({
      id: "message-1",
      conversationId: "conversation-1",
      senderUserId: "current-user",
      content: "Hello",
      createdAt: "2026-01-01T10:00:00",
    });
  });

  it("opens a direct conversation from the member avatar and sends a message", async () => {
    renderLauncher();

    fireEvent.click(screen.getByRole("button", { name: "Tùy chọn chat với Other User" }));
    fireEvent.click(screen.getByRole("button", { name: "Chat" }));

    expect(await screen.findByRole("dialog")).toBeInTheDocument();
    await waitFor(() =>
      expect(chatApi.getOrCreateDirectConversation).toHaveBeenCalledWith("other-user")
    );

    fireEvent.change(screen.getByLabelText("Tin nhắn"), {
      target: { value: "Hello" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Gửi" }));

    await waitFor(() =>
      expect(chatApi.sendMessage).toHaveBeenCalledWith("conversation-1", "Hello")
    );
  });

  it("does not offer chat for the current user", () => {
    renderLauncher("current-user");
    expect(screen.queryByRole("button")).not.toBeInTheDocument();
  });

  it("allows drafting while the conversation is unavailable and retries loading", async () => {
    vi.mocked(chatApi.getOrCreateDirectConversation)
      .mockRejectedValueOnce({ status: 404, message: "Not Found" })
      .mockResolvedValueOnce({
        id: "conversation-1",
        otherUserId: "other-user",
        createdAt: "2026-01-01T10:00:00",
      });

    renderLauncher();
    fireEvent.click(screen.getByRole("button", { name: "Tùy chọn chat với Other User" }));
    fireEvent.click(screen.getByRole("button", { name: "Chat" }));

    expect(await screen.findByText("Không tìm thấy API chat (404). Hãy thử tải lại."))
      .toBeInTheDocument();
    const messageInput = screen.getByLabelText("Tin nhắn");
    fireEvent.change(messageInput, { target: { value: "Draft while waiting" } });
    expect(messageInput).toHaveValue("Draft while waiting");

    fireEvent.click(screen.getByRole("button", { name: "Thử lại" }));
    await waitFor(() =>
      expect(chatApi.getOrCreateDirectConversation).toHaveBeenCalledTimes(2)
    );
    expect(await screen.findByRole("button", { name: "Gửi" })).toBeEnabled();
    expect(messageInput).toHaveValue("Draft while waiting");
  });
});
