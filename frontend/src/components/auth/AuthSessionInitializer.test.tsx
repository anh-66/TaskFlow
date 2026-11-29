import { StrictMode } from "react";
import { render, screen, waitFor } from "@testing-library/react";
import { authApi } from "../../api/auth";
import { userApi } from "../../api/user";
import { useAuthStore } from "../../store/auth";
import AuthSessionInitializer from "./AuthSessionInitializer";

describe("AuthSessionInitializer", () => {
  beforeEach(() => {
    localStorage.removeItem("taskflow_refresh_token");
    useAuthStore.setState({
      accessToken: null,
      refreshToken: null,
      user: null,
      isLoading: false,
    });
    vi.spyOn(authApi, "refresh").mockResolvedValue({
      accessToken: "restored-access",
      refreshToken: "rotated-refresh",
      expiresIn: 900,
    });
    vi.spyOn(userApi, "getMe").mockResolvedValue({
      id: "user-1",
      email: "user@example.com",
      displayName: "User",
    });
  });

  afterEach(() => {
    vi.restoreAllMocks();
    useAuthStore.getState().clearSession();
  });

  it("restores a saved session once in StrictMode and stores rotated tokens", async () => {
    useAuthStore.getState().setRefreshToken("saved-refresh");
    useAuthStore.setState({ isLoading: true });

    render(
      <StrictMode>
        <AuthSessionInitializer>
          <div>Application</div>
        </AuthSessionInitializer>
      </StrictMode>
    );

    expect(screen.getByText("Application")).toBeInTheDocument();
    await waitFor(() => {
      expect(useAuthStore.getState().user?.id).toBe("user-1");
    });

    expect(authApi.refresh).toHaveBeenCalledTimes(1);
    expect(authApi.refresh).toHaveBeenCalledWith({
      refreshToken: "saved-refresh",
    });
    expect(useAuthStore.getState().accessToken).toBe("restored-access");
    expect(useAuthStore.getState().refreshToken).toBe("rotated-refresh");
    expect(localStorage.getItem("taskflow_refresh_token")).toBe("rotated-refresh");
  });
});
