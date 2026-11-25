import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { CreateOrganizationModal } from "./CreateOrganizationModal";
import { organizationApi } from "../../api/organization";

vi.mock("../../api/organization", () => ({
  organizationApi: {
    create: vi.fn(),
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

describe("CreateOrganizationModal", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("không hiển thị khi isOpen = false", () => {
    render(
      <CreateOrganizationModal isOpen={false} onClose={vi.fn()} />,
      { wrapper: createWrapper() }
    );
    expect(screen.queryByText("Tạo tổ chức mới")).toBeNull();
  });

  it("hiển thị form khi isOpen = true và tạo tổ chức thành công", async () => {
    const mockOnClose = vi.fn();
    const mockOnSuccess = vi.fn();

    vi.mocked(organizationApi.create).mockResolvedValueOnce({
      id: "org-1",
      name: "Tổ chức ABC",
      description: "Mô tả ABC",
      myRole: "OWNER",
    });

    render(
      <CreateOrganizationModal
        isOpen={true}
        onClose={mockOnClose}
        onSuccess={mockOnSuccess}
      />,
      { wrapper: createWrapper() }
    );

    expect(screen.getByText("Tạo tổ chức mới")).toBeInTheDocument();

    const nameInput = screen.getByLabelText(/Tên tổ chức/i);
    const descInput = screen.getByLabelText(/Mô tả/i);

    fireEvent.change(nameInput, { target: { value: "Tổ chức ABC" } });
    fireEvent.change(descInput, { target: { value: "Mô tả ABC" } });

    const submitBtn = screen.getByRole("button", { name: "Tạo tổ chức" });
    fireEvent.click(submitBtn);

    await waitFor(() => {
      expect(organizationApi.create).toHaveBeenCalledWith({
        name: "Tổ chức ABC",
        description: "Mô tả ABC",
      });
      expect(mockOnSuccess).toHaveBeenCalledWith(
        expect.objectContaining({ id: "org-1", name: "Tổ chức ABC" })
      );
      expect(mockOnClose).toHaveBeenCalled();
    });
  });

  it("báo lỗi nếu tên tổ chức để trống", async () => {
    render(
      <CreateOrganizationModal isOpen={true} onClose={vi.fn()} />,
      { wrapper: createWrapper() }
    );

    const submitBtn = screen.getByRole("button", { name: "Tạo tổ chức" });
    fireEvent.click(submitBtn);

    expect(
      await screen.findByText("Tên tổ chức không được để trống")
    ).toBeInTheDocument();
    expect(organizationApi.create).not.toHaveBeenCalled();
  });
});
