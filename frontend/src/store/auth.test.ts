import { useAuthStore } from "./auth";

const resetStore = (state: Record<string, unknown> = {}) => {
  useAuthStore.setState({
    accessToken: null,
    refreshToken: null,
    user: null,
    isLoading: false,
    ...state,
  } as Parameters<typeof useAuthStore.setState>[0]);
};

beforeEach(() => {
  resetStore();
  localStorage.removeItem("taskflow_refresh_token");
});

afterEach(() => {
  resetStore();
  localStorage.removeItem("taskflow_refresh_token");
});

describe("useAuthStore session", () => {
  test("setSession lưu accessToken, refreshToken vào localStorage và user", () => {
    useAuthStore.getState().setSession({
      accessToken: "at",
      refreshToken: "rt",
      user: { id: "1", displayName: "Nguyen Van A" },
    });

    const s = useAuthStore.getState();
    expect(s.accessToken).toBe("at");
    expect(s.refreshToken).toBe("rt");
    expect(s.user?.id).toBe("1");
    expect(localStorage.getItem("taskflow_refresh_token")).toBe("rt");
  });

  test("clearSession xóa tất cả", () => {
    useAuthStore.getState().setSession({
      accessToken: "at",
      refreshToken: "rt",
      user: { id: "1", displayName: "Nguyen Van A" },
    });
    useAuthStore.getState().clearSession();

    const s = useAuthStore.getState();
    expect(s.accessToken).toBeNull();
    expect(s.refreshToken).toBeNull();
    expect(s.user).toBeNull();
    expect(localStorage.getItem("taskflow_refresh_token")).toBeNull();
  });

  test("restoreSession thành công: refresh rồi /users/me", async () => {
    localStorage.setItem("taskflow_refresh_token", "rt");
    resetStore({ refreshToken: "rt", isLoading: true });

    const refresh = vi.fn().mockResolvedValue({
      accessToken: "new-at",
      refreshToken: "new-rt",
    });
    const me = vi.fn().mockResolvedValue({
      user: { id: "2", displayName: "Nguyen Van B", email: "b@example.com" },
    });

    await useAuthStore.getState().restoreSession({ refresh, me });

    expect(refresh).toHaveBeenCalledTimes(1);
    expect(me).toHaveBeenCalledTimes(1);
    const s = useAuthStore.getState();
    expect(s.accessToken).toBe("new-at");
    expect(s.refreshToken).toBe("new-rt");
    expect(localStorage.getItem("taskflow_refresh_token")).toBe("new-rt");
    expect(s.user?.id).toBe("2");
    expect(s.isLoading).toBe(false);
  });

  test("restoreSession không có refreshToken thì không gọi refresh/me", async () => {
    localStorage.removeItem("taskflow_refresh_token");
    resetStore({ refreshToken: null });

    const refresh = vi.fn();
    const me = vi.fn();

    await useAuthStore.getState().restoreSession({ refresh, me });

    expect(refresh).not.toHaveBeenCalled();
    expect(me).not.toHaveBeenCalled();
    expect(useAuthStore.getState().isLoading).toBe(false);
  });

  test("restoreSession thất bại thì clearSession và isLoading false", async () => {
    localStorage.setItem("taskflow_refresh_token", "rt");
    resetStore({ refreshToken: "rt" });

    const refresh = vi.fn().mockRejectedValue(new Error("refresh failed"));
    const me = vi.fn();

    await expect(
      useAuthStore.getState().restoreSession({ refresh, me })
    ).resolves.toBeUndefined();

    expect(useAuthStore.getState().accessToken).toBeNull();
    expect(useAuthStore.getState().refreshToken).toBeNull();
    expect(useAuthStore.getState().user).toBeNull();
    expect(useAuthStore.getState().isLoading).toBe(false);
    expect(localStorage.getItem("taskflow_refresh_token")).toBeNull();
  });
});
