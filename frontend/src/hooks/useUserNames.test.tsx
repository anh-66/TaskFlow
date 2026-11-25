import { describe, it, expect, vi, beforeEach } from "vitest";
import { renderHook, waitFor } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useUserNames } from "./useUserNames";
import { userApi } from "../api/user";

vi.mock("../api/user", () => ({
  userApi: {
    lookupUsers: vi.fn(),
  },
}));

const createWrapper = () => {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });
  return ({ children }: { children: React.ReactNode }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  );
};

describe("useUserNames", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("gộp tra cứu các ID duy nhất và trả về map tên người dùng", async () => {
    vi.mocked(userApi.lookupUsers).mockResolvedValueOnce([
      { id: "u-1", displayName: "Nguyễn Văn A" },
      { id: "u-2", displayName: "Trần Thị B" },
    ]);

    const { result } = renderHook(
      () => useUserNames(["u-1", "u-2", "u-1", "", null]),
      { wrapper: createWrapper() }
    );

    await waitFor(() => {
      expect(result.current.isLoading).toBe(false);
    });

    expect(userApi.lookupUsers).toHaveBeenCalledTimes(1);
    expect(userApi.lookupUsers).toHaveBeenCalledWith(["u-1", "u-2"]);
    expect(result.current.getName("u-1")).toBe("Nguyễn Văn A");
    expect(result.current.getName("u-2")).toBe("Trần Thị B");
  });

  it("không gọi API nếu danh sách rỗng", () => {
    const { result } = renderHook(() => useUserNames([]), {
      wrapper: createWrapper(),
    });

    expect(userApi.lookupUsers).not.toHaveBeenCalled();
    expect(result.current.getName("unknown")).toBe("unknown");
  });
});
