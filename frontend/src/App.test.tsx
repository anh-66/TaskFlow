import { render, screen } from "@testing-library/react";
import App from "./App";

test("renders trang chủ trong layout", () => {
  render(<App />);
  expect(screen.getByText(/Trang chủ - TaskFlow/)).toBeInTheDocument();
});
