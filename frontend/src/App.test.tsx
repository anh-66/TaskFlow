import { render, screen } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { RouterProvider, createMemoryRouter } from "react-router-dom";
import AppLayout from "./components/Layout";
import { useAuthStore } from "./store/auth";

vi.mock("./store/auth", () => ({
  useAuthStore: vi.fn(),
}));

vi.mock("./api/organization", () => ({
  organizationApi: {
    list: vi.fn().mockResolvedValue({ items: [], total: 0, page: 0, size: 50 }),
  },
}));

vi.mock("./api/project", () => ({
  projectApi: {
    listByOrg: vi.fn().mockResolvedValue({ content: [], totalElements: 0, totalPages: 0, size: 50, number: 0 }),
  },
}));

test("renders trang chủ trong layout", () => {
  vi.mocked(useAuthStore).mockReturnValue({
    user: { id: "1", displayName: "Tester", email: "test@example.com" },
    accessToken: "token",
    refreshToken: "token",
    isLoading: false,
    clearSession: vi.fn(),
  } as any);

  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false } },
  });

  const testRouter = createMemoryRouter(
    [
      {
        path: "/",
        element: <AppLayout />,
        children: [
          {
            index: true,
            element: <div>Trang chủ - TaskFlow</div>,
          },
        ],
      },
    ],
    { initialEntries: ["/"] }
  );

  render(
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={testRouter} />
    </QueryClientProvider>
  );

  expect(screen.getByText(/Trang chủ - TaskFlow/)).toBeInTheDocument();
});
