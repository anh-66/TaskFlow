import { useState, type ReactNode } from "react";
import { Link, NavLink, Outlet } from "react-router-dom";
import { useAuthStore } from "../store/auth";
import { useAuth } from "../hooks/useAuth";

export default function AdminLayout() {
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const user = useAuthStore((state) => state.user);
  const { logout } = useAuth();

  const closeSidebar = () => setSidebarOpen(false);

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 lg:flex">
      {sidebarOpen && (
        <button
          type="button"
          aria-label="Đóng menu quản trị"
          className="fixed inset-0 z-30 bg-slate-950/50 lg:hidden"
          onClick={closeSidebar}
        />
      )}
      <aside
        className={`fixed inset-y-0 left-0 z-40 flex w-72 flex-col bg-slate-950 text-slate-200 transition-transform lg:static lg:translate-x-0 ${
          sidebarOpen ? "translate-x-0" : "-translate-x-full"
        }`}
        aria-label="Điều hướng quản trị"
      >
        <div className="flex h-16 items-center justify-between border-b border-white/10 px-5">
          <Link to="/admin" onClick={closeSidebar} className="flex items-center gap-3">
            <span className="grid h-9 w-9 place-items-center rounded-lg bg-blue-700 font-bold text-white">
              TF
            </span>
            <span className="font-semibold tracking-wide text-white">TaskFlow</span>
          </Link>
          <button
            type="button"
            className="rounded p-2 text-slate-400 hover:bg-white/10 hover:text-white lg:hidden"
            aria-label="Ẩn menu quản trị"
            onClick={closeSidebar}
          >
            Đóng
          </button>
        </div>
        <div className="px-5 py-5">
          <span className="inline-flex items-center gap-2 rounded-full bg-blue-500/15 px-3 py-1 text-xs font-semibold uppercase tracking-wider text-blue-300">
            <span className="h-1.5 w-1.5 rounded-full bg-blue-400" />
            Admin
          </span>
        </div>
        <nav className="flex-1 space-y-6 overflow-y-auto px-3 pb-4" aria-label="Mục quản trị">
          <AdminNavGroup title="Quản trị hệ thống">
            <AdminNavLink to="/admin" end onClick={closeSidebar}>
              Tổng quan hệ thống
            </AdminNavLink>
            <AdminNavLink to="/admin/users" onClick={closeSidebar}>
              Quản lý người dùng
            </AdminNavLink>
            <AdminNavLink to="/admin/audit-logs" onClick={closeSidebar}>
              Nhật ký hoạt động
            </AdminNavLink>
          </AdminNavGroup>
          <AdminNavGroup title="Tiếp nhận báo cáo">
            <AdminNavLink to="/admin/reports" onClick={closeSidebar}>
              Báo cáo từ người dùng
            </AdminNavLink>
          </AdminNavGroup>
          <AdminNavGroup title="Cá nhân">
            <AdminNavLink to="/admin/profile" onClick={closeSidebar}>
              Hồ sơ cá nhân
            </AdminNavLink>
          </AdminNavGroup>
        </nav>
        <div className="border-t border-white/10 p-4">
          <p className="truncate text-sm font-medium text-white">{user?.displayName || "Quản trị viên"}</p>
          <p className="truncate text-xs text-slate-400">{user?.email}</p>
          <button
            type="button"
            onClick={() => void logout()}
            className="mt-4 flex w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-sm text-slate-300 hover:bg-white/10 hover:text-white"
          >
            Đăng xuất
          </button>
        </div>
      </aside>

      <div className="flex min-h-screen min-w-0 flex-1 flex-col">
        <header className="sticky top-0 z-20 flex h-16 items-center justify-between border-b border-slate-200 bg-white/95 px-4 backdrop-blur sm:px-6 lg:px-8">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setSidebarOpen(true)}
              className="rounded-lg border border-slate-200 px-3 py-2 text-sm font-medium text-slate-700 lg:hidden"
              aria-label="Mở menu quản trị"
            >
              Menu
            </button>
            <span className="text-xs font-semibold uppercase tracking-widest text-blue-700">Khu vực quản trị</span>
          </div>
          <span className="hidden max-w-48 truncate text-sm font-medium text-slate-600 sm:block">
            {user?.displayName}
          </span>
        </header>
        <main className="w-full flex-1 p-4 sm:p-6 lg:p-8">
          <Outlet />
        </main>
      </div>
    </div>
  );
}

interface AdminNavLinkProps {
  to: string;
  end?: boolean;
  onClick: () => void;
  children: string;
}

function AdminNavLink({ to, end, onClick, children }: AdminNavLinkProps) {
  return (
    <NavLink
      to={to}
      end={end}
      onClick={onClick}
      className={({ isActive }) =>
        `flex items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition ${
          isActive
            ? "bg-blue-700 text-white shadow-sm"
            : "text-slate-300 hover:bg-white/10 hover:text-white"
        }`
      }
    >
      <span className="h-1.5 w-1.5 rounded-full bg-current" aria-hidden="true" />
      {children}
    </NavLink>
  );
}

function AdminNavGroup({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-2">
      <h2 className="px-3 text-[11px] font-semibold uppercase tracking-wider text-slate-500">{title}</h2>
      <div className="space-y-1">{children}</div>
    </section>
  );
}
