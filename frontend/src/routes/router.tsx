import { createBrowserRouter } from "react-router-dom";
import Layout from "../components/Layout";

export const router = createBrowserRouter([
  {
    path: "/",
    Component: Layout,
    children: [
      {
        index: true,
        Component: () => <div className="p-4">Trang chủ - TaskFlow</div>,
      },
    ],
  },
]);
