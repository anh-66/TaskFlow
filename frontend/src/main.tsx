import { Toaster } from "react-hot-toast";
import { StrictMode } from "react";
import ReactDOM from "react-dom/client";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import App from "./App";
import AuthSessionInitializer from "./components/auth/AuthSessionInitializer";
import "./index.css";
import ErrorBoundary from "./components/common/ErrorBoundary";

document.documentElement.classList.toggle(
  "dark",
  localStorage.getItem("taskflow_theme_preference") === "dark"
);

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

ReactDOM.createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <ErrorBoundary>
        <AuthSessionInitializer>
          <App />
        </AuthSessionInitializer>
        <Toaster position="top-right" reverseOrder={false} />
      </ErrorBoundary>
    </QueryClientProvider>
  </StrictMode>
);
