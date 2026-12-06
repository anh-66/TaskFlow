import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useSearchParams } from "react-router-dom";
import toast from "react-hot-toast";
import { adminUserApi, type AdminUser, type AdminUserFilters, type AdminUserStatus, type PlatformRole } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { ConfirmDialog } from "../../components/common/ConfirmDialog";

const PAGE_SIZE_OPTIONS = [20, 50, 100];

export default function AdminUsersPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const queryClient = useQueryClient();
  const currentUserId = useAuthStore((state) => state.user?.id);
  const queryString = searchParams.toString();
  const filters = useMemo(() => parseFilters(searchParams), [queryString]);
  const [searchText, setSearchText] = useState(filters.q ?? "");
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [lockDialogOpen, setLockDialogOpen] = useState(false);
  const [unlockDialogOpen, setUnlockDialogOpen] = useState(false);
  const [lockReason, setLockReason] = useState("");
  const [actionError, setActionError] = useState("");

  useEffect(() => {
    setSearchText(filters.q ?? "");
  }, [filters.q]);

  useEffect(() => {
    if (searchText.trim() === (filters.q ?? "")) return;
    const timer = window.setTimeout(() => {
      updateParams(searchParams, setSearchParams, { q: searchText.trim(), page: "0" });
    }, 300);
    return () => window.clearTimeout(timer);
  }, [searchText, filters.q, searchParams, setSearchParams]);

  const usersQuery = useQuery({
    queryKey: ["admin-users", queryString],
    queryFn: () => adminUserApi.listUsers(filters),
  });
  const detailsQuery = useQuery({
    queryKey: ["admin-user", selectedId],
    queryFn: () => adminUserApi.getUser(selectedId!),
    enabled: Boolean(selectedId),
  });

  const actionMutation = useMutation({
    mutationFn: async (action: { type: "lock"; id: string; reason: string } | { type: "unlock"; id: string }) =>
      action.type === "lock"
        ? adminUserApi.lockUser(action.id, action.reason)
        : adminUserApi.unlockUser(action.id),
    onSuccess: async (_result, action) => {
      toast.success(action.type === "lock" ? "Đã khóa tài khoản." : "Đã mở khóa tài khoản.");
      setLockDialogOpen(false);
      setUnlockDialogOpen(false);
      setLockReason("");
      setActionError("");
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["admin-users"] }),
        queryClient.invalidateQueries({ queryKey: ["admin-user", action.id] }),
      ]);
    },
    onError: (error: unknown) => {
      const normalized = normalizeError(error);
      const message = normalized.status === 422
        ? normalized.message || "Thao tác này không được phép."
        : normalized.status === 403
          ? "Phiên hiện tại không có quyền thực hiện thao tác này."
          : normalized.message || "Không thể cập nhật tài khoản.";
      setActionError(message);
      toast.error(message);
    },
  });

  const updateFilter = (key: string, value: string) => {
    updateParams(searchParams, setSearchParams, { [key]: value, page: "0" });
  };
  const selectedUser = usersQuery.data?.content.find((user) => user.id === selectedId);
  const details = detailsQuery.data;
  const target = details ?? selectedUser;
  const actionDisabled = !target || target.id === currentUserId || target.platformRole === "SYSTEM_ADMIN";

  return (
    <section className="space-y-6">
      <header className="flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-sm font-semibold uppercase tracking-wider text-indigo-700">Quản trị</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-950">Người dùng</h1>
          <p className="mt-1 text-sm text-slate-500">Chỉ quản lý thông tin tài khoản nền tảng.</p>
        </div>
        {usersQuery.data && (
          <span className="text-sm text-slate-500">{usersQuery.data.totalElements} tài khoản</span>
        )}
      </header>

      <div className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm md:grid-cols-2 xl:grid-cols-4">
        <label className="text-sm font-medium text-slate-700">
          Tìm kiếm
          <input
            type="search"
            value={searchText}
            onChange={(event) => setSearchText(event.target.value)}
            placeholder="Email hoặc tên hiển thị"
            className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal outline-none focus:border-indigo-500 focus:ring-2 focus:ring-indigo-100"
          />
        </label>
        <label className="text-sm font-medium text-slate-700">
          Trạng thái
          <select value={filters.status ?? ""} onChange={(event) => updateFilter("status", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">Tất cả</option>
            <option value="ACTIVE">Đang hoạt động</option>
            <option value="LOCKED">Đã khóa</option>
            <option value="INACTIVE">Không hoạt động</option>
          </select>
        </label>
        <label className="text-sm font-medium text-slate-700">
          Vai trò nền tảng
          <select value={filters.platformRole ?? ""} onChange={(event) => updateFilter("platformRole", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">Tất cả</option>
            <option value="USER">USER</option>
            <option value="SYSTEM_ADMIN">SYSTEM_ADMIN</option>
          </select>
        </label>
        <label className="text-sm font-medium text-slate-700">
          Sắp xếp
          <select value={filters.sort} onChange={(event) => updateFilter("sort", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="createdAt">Ngày tạo mới nhất</option>
            <option value="lastLoginAt">Đăng nhập gần đây</option>
            <option value="email">Email</option>
          </select>
        </label>
        <label className="text-sm font-medium text-slate-700">
          Tạo từ
          <input type="date" value={filters.createdFrom ?? ""} onChange={(event) => updateFilter("createdFrom", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium text-slate-700">
          Tạo đến
          <input type="date" value={filters.createdTo ?? ""} onChange={(event) => updateFilter("createdTo", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium text-slate-700">
          Số dòng
          <select value={filters.size} onChange={(event) => updateFilter("size", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            {PAGE_SIZE_OPTIONS.map((size) => <option key={size} value={size}>{size} mỗi trang</option>)}
          </select>
        </label>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {usersQuery.isLoading ? (
          <div className="p-8 text-center text-sm text-slate-500" role="status">Đang tải người dùng...</div>
        ) : usersQuery.isError ? (
          <div className="p-8 text-center">
            <p className="text-sm text-red-700">{errorMessage(usersQuery.error, "Không thể tải danh sách người dùng.")}</p>
            <button type="button" onClick={() => void usersQuery.refetch()} className="mt-3 rounded-lg border px-3 py-2 text-sm font-medium text-slate-700">Thử lại</button>
          </div>
        ) : usersQuery.data?.content.length === 0 ? (
          <p className="p-8 text-center text-sm text-slate-500">Không tìm thấy người dùng phù hợp.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-[850px] w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-3 font-semibold">Tài khoản</th>
                  <th className="px-4 py-3 font-semibold">Trạng thái</th>
                  <th className="px-4 py-3 font-semibold">Vai trò</th>
                  <th className="px-4 py-3 font-semibold">Ngày tạo</th>
                  <th className="px-4 py-3 font-semibold">Đăng nhập cuối</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {usersQuery.data?.content.map((user) => (
                  <tr key={user.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <button type="button" onClick={() => { setSelectedId(user.id); setActionError(""); }} className="text-left">
                        <span className="block font-medium text-indigo-700 hover:underline">{user.email}</span>
                        <span className="mt-0.5 block text-xs text-slate-500">{user.displayName}</span>
                      </button>
                    </td>
                    <td className="px-4 py-3"><StatusBadge status={user.status} /></td>
                    <td className="px-4 py-3"><RoleBadge role={user.platformRole} /></td>
                    <td className="px-4 py-3 text-slate-600">{formatDate(user.createdAt)}</td>
                    <td className="px-4 py-3 text-slate-600">{formatDate(user.lastLoginAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {usersQuery.data && (
          <footer className="flex flex-col gap-3 border-t border-slate-200 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
            <span className="text-sm text-slate-500">Trang {filters.page + 1} / {Math.max(usersQuery.data.totalPages, 1)}</span>
            <div className="flex gap-2">
              <button type="button" disabled={filters.page === 0} onClick={() => updateFilter("page", String(filters.page - 1))} className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm disabled:cursor-not-allowed disabled:opacity-40">Trước</button>
              <button type="button" disabled={filters.page + 1 >= usersQuery.data.totalPages} onClick={() => updateFilter("page", String(filters.page + 1))} className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm disabled:cursor-not-allowed disabled:opacity-40">Tiếp</button>
            </div>
          </footer>
        )}
      </div>

      {selectedId && (
        <div className="fixed inset-0 z-40 flex justify-end bg-slate-950/40" onMouseDown={(event) => { if (event.target === event.currentTarget) setSelectedId(null); }}>
          <aside role="dialog" aria-modal="true" aria-labelledby="user-drawer-title" className="h-full w-full max-w-xl overflow-y-auto bg-white p-5 shadow-2xl sm:p-7">
            <div className="flex items-start justify-between gap-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-indigo-700">Tài khoản nền tảng</p>
                <h2 id="user-drawer-title" className="mt-1 text-xl font-bold text-slate-950">Chi tiết người dùng</h2>
              </div>
              <button type="button" onClick={() => setSelectedId(null)} aria-label="Đóng chi tiết" className="rounded-lg border px-3 py-1.5 text-sm">Đóng</button>
            </div>
            {detailsQuery.isLoading ? (
              <p className="py-8 text-sm text-slate-500" role="status">Đang tải chi tiết...</p>
            ) : detailsQuery.isError ? (
              <p className="py-8 text-sm text-red-700">{errorMessage(detailsQuery.error, "Không thể tải chi tiết người dùng.")}</p>
            ) : details ? (
              <>
                <dl className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <Detail label="Email" value={details.email} />
                  <Detail label="Tên hiển thị" value={details.displayName} />
                  <Detail label="Trạng thái" value={details.status} />
                  <Detail label="Vai trò nền tảng" value={details.platformRole} />
                  <Detail label="Ngày tạo" value={formatDate(details.createdAt)} />
                  <Detail label="Đăng nhập cuối" value={formatDate(details.lastLoginAt)} />
                  <Detail label="Khóa lúc" value={formatDate(details.lockedAt)} />
                  <Detail label="Refresh token còn hiệu lực" value={String(details.activeRefreshTokenCount)} />
                  <div className="sm:col-span-2"><Detail label="Lý do khóa" value={details.lockedReason || "—"} /></div>
                </dl>
                {actionError && <p className="mt-5 rounded-lg bg-red-50 p-3 text-sm text-red-800" role="alert">{actionError}</p>}
                <div className="mt-7 flex flex-wrap gap-3">
                  {details.status === "LOCKED" ? (
                    <button type="button" disabled={actionDisabled || actionMutation.isPending} onClick={() => setUnlockDialogOpen(true)} className="rounded-lg bg-emerald-700 px-4 py-2 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">Mở khóa</button>
                  ) : (
                    <button type="button" disabled={actionDisabled || actionMutation.isPending} onClick={() => { setLockReason(""); setActionError(""); setLockDialogOpen(true); }} className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">Khóa tài khoản</button>
                  )}
                  {actionDisabled && <span className="self-center text-xs text-slate-500">Không thể khóa hoặc mở khóa tài khoản của chính mình hoặc quản trị viên nền tảng.</span>}
                </div>
              </>
            ) : null}
          </aside>
        </div>
      )}

      {lockDialogOpen && details && (
        <div className="fixed inset-0 z-50 grid place-items-center bg-slate-950/50 p-4">
          <form
            role="dialog"
            aria-modal="true"
            aria-labelledby="lock-dialog-title"
            className="w-full max-w-md rounded-xl bg-white p-6 shadow-xl"
            onSubmit={(event) => {
              event.preventDefault();
              if (!lockReason.trim() || lockReason.length > 500) return;
              actionMutation.mutate({ type: "lock", id: details.id, reason: lockReason.trim() });
            }}
          >
            <h2 id="lock-dialog-title" className="text-lg font-bold">Khóa tài khoản</h2>
            <p className="mt-1 text-sm text-slate-500">Nhập lý do khóa cho {details.email}.</p>
            <label className="mt-4 block text-sm font-medium">
              Lý do <span className="text-red-600">*</span>
              <textarea required maxLength={500} value={lockReason} onChange={(event) => setLockReason(event.target.value)} rows={4} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" />
            </label>
            <p className="mt-1 text-right text-xs text-slate-500">{lockReason.length}/500</p>
            {actionError && <p className="mt-3 text-sm text-red-700" role="alert">{actionError}</p>}
            <div className="mt-5 flex justify-end gap-2">
              <button type="button" disabled={actionMutation.isPending} onClick={() => setLockDialogOpen(false)} className="rounded-lg border px-4 py-2 text-sm">Hủy</button>
              <button type="submit" disabled={!lockReason.trim() || actionMutation.isPending} className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">Xác nhận khóa</button>
            </div>
          </form>
        </div>
      )}

      <ConfirmDialog
        isOpen={unlockDialogOpen}
        title="Mở khóa tài khoản"
        message={`Bạn có chắc muốn mở khóa ${details?.email ?? "tài khoản này"}?`}
        confirmText="Mở khóa"
        isLoading={actionMutation.isPending}
        onCancel={() => setUnlockDialogOpen(false)}
        onConfirm={() => details && actionMutation.mutate({ type: "unlock", id: details.id })}
      />
    </section>
  );
}

function parseFilters(params: URLSearchParams): AdminUserFilters {
  const page = Number.parseInt(params.get("page") ?? "0", 10);
  const size = Number.parseInt(params.get("size") ?? "20", 10);
  const sort = params.get("sort");
  return {
    q: params.get("q") || undefined,
    status: asStatus(params.get("status")),
    platformRole: asPlatformRole(params.get("platformRole")),
    createdFrom: params.get("createdFrom") || undefined,
    createdTo: params.get("createdTo") || undefined,
    page: Number.isFinite(page) && page >= 0 ? page : 0,
    size: PAGE_SIZE_OPTIONS.includes(size) ? size : 20,
    sort: sort === "email" || sort === "lastLoginAt" ? sort : "createdAt",
  };
}

function updateParams(
  current: URLSearchParams,
  setSearchParams: (next: URLSearchParams, options?: { replace?: boolean }) => void,
  values: Record<string, string>
) {
  const next = new URLSearchParams(current);
  Object.entries(values).forEach(([key, value]) => {
    if (value) next.set(key, value);
    else next.delete(key);
  });
  setSearchParams(next, { replace: true });
}

function asStatus(value: string | null): AdminUserStatus | undefined {
  return value === "ACTIVE" || value === "LOCKED" || value === "INACTIVE" ? value : undefined;
}

function asPlatformRole(value: string | null): PlatformRole | undefined {
  return value === "USER" || value === "SYSTEM_ADMIN" ? value : undefined;
}

function formatDate(value: string | null | undefined) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat("vi-VN").format(date);
}

function errorMessage(error: unknown, fallback: string) {
  const normalized = normalizeError(error);
  if (normalized.status === 403) return "Bạn không có quyền xem dữ liệu này.";
  return normalized.message || fallback;
}

function StatusBadge({ status }: { status: AdminUser["status"] }) {
  const styles = status === "ACTIVE"
    ? "bg-emerald-50 text-emerald-700 ring-emerald-600/20"
    : status === "LOCKED"
      ? "bg-red-50 text-red-700 ring-red-600/20"
      : "bg-slate-100 text-slate-600 ring-slate-500/20";
  const label = status === "ACTIVE" ? "Đang hoạt động" : status === "LOCKED" ? "Đã khóa" : "Không hoạt động";
  return <span className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ring-1 ring-inset ${styles}`}>{label}</span>;
}

function RoleBadge({ role }: { role: PlatformRole }) {
  return <span className={`rounded px-2 py-1 text-xs font-semibold ${role === "SYSTEM_ADMIN" ? "bg-indigo-50 text-indigo-700" : "bg-slate-100 text-slate-600"}`}>{role}</span>;
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt>
      <dd className="mt-1 break-words text-sm text-slate-900">{value}</dd>
    </div>
  );
}
