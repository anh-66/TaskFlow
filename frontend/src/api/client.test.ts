import axios from "axios";
import type { AuthState } from "../store/auth";
import { useAuthStore } from "../store/auth";

type AxiosMockInstance = {
  (config: unknown): unknown;
  interceptors: {
    request: { use: ReturnType<typeof vi.fn> };
    response: { use: ReturnType<typeof vi.fn> };
  };
  post: ReturnType<typeof vi.fn>;
  request: ReturnType<typeof vi.fn>;
};

vi.mock("../store/auth", () => ({
  useAuthStore: { getState: vi.fn() },
}));

vi.mock("axios", () => {
  const isAxiosError = vi.fn((e: unknown) =>
    Boolean(e && typeof e === "object" && "isAxiosError" in e)
  );
  return {
    default: {
      create: vi.fn(() => {
        const post = vi.fn();
        const request = vi.fn();
        const instance = vi.fn((config: unknown) => request(config)) as unknown as AxiosMockInstance;
        instance.interceptors = {
          request: { use: vi.fn() },
          response: { use: vi.fn() },
        };
        instance.post = post;
        instance.request = request;
        return instance;
      }),
      isAxiosError,
    },
    isAxiosError,
  };
});

let responseRejected: ((err: unknown) => unknown) | null = null;
let mockInstance: AxiosMockInstance | null = null;

function captureInterceptors() {
  const createMock = vi.mocked(axios.create);
  const call = createMock.mock.results.at(-1);
  if (call && call.type === "return") {
    mockInstance = call.value as unknown as AxiosMockInstance;
    mockInstance.interceptors.response.use.mock.calls.forEach((args: unknown[]) => {
      if (args[1] && typeof args[1] === "function") {
        responseRejected = args[1] as (err: unknown) => unknown;
      }
    });
  }
  return mockInstance;
}

function mockAuthState(overrides: Partial<AuthState> = {}) {
  const base: AuthState = {
    accessToken: "old-token",
    refreshToken: "refresh-token",
    user: null,
    isLoading: false,
    setAccessToken: vi.fn(),
    setRefreshToken: vi.fn(),
    setUser: vi.fn(),
    setSession: vi.fn(),
    clearSession: vi.fn(),
    setLoading: vi.fn(),
    restoreSession: vi.fn(),
    ...overrides,
  };
  vi.mocked(useAuthStore.getState).mockReturnValue({ ...base, ...overrides });
}

async function setupClient() {
  await import("./client");
  return captureInterceptors();
}

beforeEach(() => {
  vi.resetModules();
  responseRejected = null;
  mockInstance = null;
});

type RetryConfig = {
  url: string;
  headers: Record<string, string>;
  _retry?: boolean;
};

const build401Error = (url: string) => {
  const config: RetryConfig = { url, headers: {}, _retry: undefined };
  return {
    response: { status: 401, data: { message: "Unauthorized" } },
    config,
    isAxiosError: true,
  } as const;
};

describe("apiClient interceptor", () => {
  test("401 -> refresh thành công -> gọi lại request gốc", async () => {
    const instance = (await setupClient()) as AxiosMockInstance;
    mockAuthState();

    const error = build401Error("/tasks/1");

    vi.mocked(instance.post).mockResolvedValueOnce({
      data: { accessToken: "new-token", refreshToken: "new-refresh-token" },
    });
    vi.mocked(instance.request).mockResolvedValueOnce({ data: { ok: true } });

    const result = await responseRejected!(error);

    expect(result).toEqual({ data: { ok: true } });
    expect(instance.post).toHaveBeenCalledWith("/auth/refresh", {
      refreshToken: "refresh-token",
    });
    expect(error.config.headers["Authorization"]).toBe("Bearer new-token");
    expect(error.config._retry).toBe(true);
    expect(useAuthStore.getState().setAccessToken).toHaveBeenCalledWith(
      "new-token"
    );
    expect(useAuthStore.getState().setRefreshToken).toHaveBeenCalledWith(
      "new-refresh-token"
    );
  });

  test("nhiều request 401 cùng lúc chỉ gọi refresh một lần", async () => {
    const instance = (await setupClient()) as AxiosMockInstance;
    mockAuthState();

    const error1 = build401Error("/tasks/1");
    const error2 = build401Error("/tasks/2");

    vi.mocked(instance.post).mockResolvedValueOnce({
      data: { accessToken: "new-token", refreshToken: "new-refresh-token" },
    });
    vi.mocked(instance.request).mockResolvedValue({ data: { ok: true } });

    const p1 = responseRejected!(error1);
    const p2 = responseRejected!(error2);

    expect(instance.post).toHaveBeenCalledTimes(1);

    await p1;
    await p2;

    expect(instance.post).toHaveBeenCalledTimes(1);
    expect(error1.config.headers["Authorization"]).toBe("Bearer new-token");
    expect(error2.config.headers["Authorization"]).toBe("Bearer new-token");
  });

  test("refresh thất bại => xóa phiên và chuyển về /login", async () => {
    const instance = (await setupClient()) as AxiosMockInstance;
    const clearSession = vi.fn();
    mockAuthState({ clearSession });

    const error = build401Error("/tasks/1");

    vi.mocked(instance.post).mockRejectedValueOnce(new Error("refresh failed"));

    // Override window.location để kiểm soát redirect trong jsdom
    const locSpy = { href: "/" };
    const origLoc = window.location;
    Object.defineProperty(window, "location", {
      value: locSpy,
      configurable: true,
      writable: true,
    });

    try {
      await expect(responseRejected!(error)).rejects.toBeDefined();

      expect(clearSession).toHaveBeenCalled();
      expect(locSpy.href).toBe("/login");
    } finally {
      Object.defineProperty(window, "location", {
        value: origLoc,
        configurable: true,
        writable: true,
      });
    }
  });

  test("không gọi refresh cho endpoint /auth/login hoặc /auth/refresh", async () => {
    const instance = (await setupClient()) as AxiosMockInstance;
    mockAuthState();

    const errorLogin = build401Error("/auth/login");
    const errorRefresh = build401Error("/auth/refresh");

    await expect(responseRejected!(errorLogin)).rejects.toBeDefined();
    await expect(responseRejected!(errorRefresh)).rejects.toBeDefined();

    // Không được gọi refresh vì là endpoint auth
    expect(instance.post).not.toHaveBeenCalled();
  });

  test("không gọi refresh hoặc redirect về /login cho endpoint OTP công khai", async () => {
    const instance = (await setupClient()) as AxiosMockInstance;
    const clearSession = vi.fn();
    mockAuthState({ clearSession });

    const locSpy = { href: "/forgot-password" };
    const origLoc = window.location;
    Object.defineProperty(window, "location", {
      value: locSpy,
      configurable: true,
      writable: true,
    });

    try {
      await expect(responseRejected!(build401Error("/auth/register/otp"))).rejects.toBeDefined();
      await expect(responseRejected!(build401Error("/auth/forgot-password/otp"))).rejects.toBeDefined();
      await expect(responseRejected!(build401Error("/auth/forgot-password/reset"))).rejects.toBeDefined();

      expect(instance.post).not.toHaveBeenCalled();
      expect(clearSession).not.toHaveBeenCalled();
      expect(locSpy.href).toBe("/forgot-password");
    } finally {
      Object.defineProperty(window, "location", {
        value: origLoc,
        configurable: true,
        writable: true,
      });
    }
  });
});

describe("normalizeError", () => {
  test("chuyển lỗi axios thành ApiError có fieldErrors", async () => {
    await setupClient();
    const { normalizeError } = await import("./client");

    const err = {
      isAxiosError: true,
      response: {
        status: 400,
        data: {
          message: "Validation failed",
          fieldErrors: { email: "email không hợp lệ" },
        },
      },
      message: "Request failed",
    } as unknown;

    const result = normalizeError(err);
    expect(result).toEqual({
      status: 400,
      message: "Validation failed",
      fieldErrors: { email: "email không hợp lệ" },
    });
  });

  test("lỗi không phải axios trả về status 0", async () => {
    await setupClient();
    const { normalizeError } = await import("./client");

    const result = normalizeError(new Error("mất kết nối"));
    expect(result).toEqual({
      status: 0,
      message: "mất kết nối",
    });
  });
});
