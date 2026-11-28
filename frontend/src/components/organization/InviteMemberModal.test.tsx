import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { InviteMemberModal } from "./InviteMemberModal";
import { organizationApi } from "../../api/organization";

vi.mock("../../api/organization", () => ({
  organizationApi: {
    inviteMember: vi.fn(),
  },
}));

const createWrapper = () => {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false },
      mutations: { retry: false },
    },
  });
  return ({ children }: { children: React.ReactNode }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  );
};

describe("InviteMemberModal", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("mời thành viên thành công và hướng dẫn người nhận dùng chuông thông báo", async () => {
    vi.mocked(organizationApi.inviteMember).mockResolvedValueOnce({
      invitationId: "inv-1",
      email: "colleague@example.com",
      role: "MEMBER",
      expiresAt: "2026-12-01T00:00:00",
      token: "secret-token-123",
    });

    render(
      <InviteMemberModal isOpen={true} orgId="org-1" onClose={vi.fn()} />,
      { wrapper: createWrapper() }
    );

    const emailInput = screen.getByLabelText(/Địa chỉ Email/i);
    fireEvent.change(emailInput, { target: { value: "colleague@example.com" } });

    const submitBtn = screen.getByRole("button", { name: /Gửi lời mời/i });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(organizationApi.inviteMember).toHaveBeenCalledWith("org-1", {
        email: "colleague@example.com",
        role: "MEMBER",
      });
      expect(screen.getByText("Tạo lời mời thành công!")).toBeInTheDocument();
      expect(screen.getByText(/colleague@example.com/)).toBeInTheDocument();
      expect(screen.getByText(/chuông thông báo/)).toBeInTheDocument();
      expect(screen.queryByDisplayValue(/secret-token-123/)).not.toBeInTheDocument();
    });
  });
});
