import { useEffect, useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useSearchParams } from "react-router-dom";
import toast from "react-hot-toast";
import { adminUserApi, type AdminUser, type AdminUserFilters, type AdminUserStatus, type PlatformRole } from "../../api/admin";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { ConfirmDialog } from "../../components/common/ConfirmDialog";
import { useLanguage } from "../../i18n/LanguageContext";

const PAGE_SIZE_OPTIONS = [20, 50, 100];

export default function AdminUsersPage() {
  const { language, text } = useLanguage();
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
      toast.success(action.type === "lock" ? text("Đã khóa tài khoản.", "Account locked.") : text("Đã mở khóa tài khoản.", "Account unlocked."));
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
        ? (language === "vi" ? normalized.message || "Thao tác này không được phép." : "This action is not allowed.")
        : normalized.status === 403
          ? text("Phiên hiện tại không có quyền thực hiện thao tác này.", "Your current session cannot perform this action.")
          : language === "vi" ? normalized.message || "Không thể cập nhật tài khoản." : "Could not update the account.";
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
          <p className="text-sm font-semibold uppercase tracking-wider text-blue-700">{text("Quản trị", "Administration")}</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-950">{text("Người dùng", "Users")}</h1>
          <p className="mt-1 text-sm text-slate-500">{text("Chỉ quản lý thông tin tài khoản nền tảng.", "Manage platform account information only.")}</p>
        </div>
        {usersQuery.data && (
          <span className="text-sm text-slate-500">{usersQuery.data.totalElements} {text("tài khoản", "accounts")}</span>
        )}
      </header>

      <div className="grid gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-sm md:grid-cols-2 xl:grid-cols-4">
        <label className="text-sm font-medium text-slate-700">
          {text("Tìm kiếm", "Search")}
          <input
            type="search"
            value={searchText}
            onChange={(event) => setSearchText(event.target.value)}
            placeholder={text("Email hoặc tên hiển thị", "Email or display name")}
            className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal outline-none focus:border-blue-500 focus:ring-2 focus:ring-blue-100"
          />
        </label>
        <label className="text-sm font-medium text-slate-700">
          {text("Trạng thái", "Status")}
          <select value={filters.status ?? ""} onChange={(event) => updateFilter("status", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">{text("Tất cả", "All")}</option>
            <option value="ACTIVE">{text("Đang hoạt động", "Active")}</option>
            <option value="LOCKED">{text("Đã khóa", "Locked")}</option>
            <option value="INACTIVE">{text("Không hoạt động", "Inactive")}</option>
          </select>
        </label>
        <label className="text-sm font-medium text-slate-700">
          {text("Vai trò nền tảng", "Platform role")}
          <select value={filters.platformRole ?? ""} onChange={(event) => updateFilter("platformRole", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="">{text("Tất cả", "All")}</option>
            <option value="USER">{text("Người dùng", "User")}</option>
            <option value="SYSTEM_ADMIN">{text("Quản trị viên hệ thống", "System administrator")}</option>
          </select>
        </label>
        <label className="text-sm font-medium text-slate-700">
          {text("Sắp xếp", "Sort by")}
          <select value={filters.sort} onChange={(event) => updateFilter("sort", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            <option value="createdAt">{text("Ngày tạo mới nhất", "Newest")}</option>
            <option value="lastLoginAt">{text("Đăng nhập gần đây", "Recent sign-in")}</option>
            <option value="email">Email</option>
          </select>
        </label>
        <label className="text-sm font-medium text-slate-700">
          {text("Tạo từ", "Created from")}
          <input type="date" value={filters.createdFrom ?? ""} onChange={(event) => updateFilter("createdFrom", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium text-slate-700">
          {text("Tạo đến", "Created to")}
          <input type="date" value={filters.createdTo ?? ""} onChange={(event) => updateFilter("createdTo", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 px-3 py-2 font-normal" />
        </label>
        <label className="text-sm font-medium text-slate-700">
          {text("Số dòng", "Rows")}
          <select value={filters.size} onChange={(event) => updateFilter("size", event.target.value)} className="mt-1.5 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 font-normal">
            {PAGE_SIZE_OPTIONS.map((size) => <option key={size} value={size}>{size} {text("mỗi trang", "per page")}</option>)}
          </select>
        </label>
      </div>

      <div className="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
        {usersQuery.isLoading ? (
          <div className="p-8 text-center text-sm text-slate-500" role="status">{text("Đang tải người dùng...", "Loading users...")}</div>
        ) : usersQuery.isError ? (
          <div className="p-8 text-center">
            <p className="text-sm text-red-700">{errorMessage(usersQuery.error, text("Không thể tải danh sách người dùng.", "Could not load users."), language)}</p>
            <button type="button" onClick={() => void usersQuery.refetch()} className="mt-3 rounded-lg border px-3 py-2 text-sm font-medium text-slate-700">{text("Thử lại", "Try again")}</button>
          </div>
        ) : usersQuery.data?.content.length === 0 ? (
          <p className="p-8 text-center text-sm text-slate-500">{text("Không tìm thấy người dùng phù hợp.", "No matching users found.")}</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-[850px] w-full text-left text-sm">
              <thead className="bg-slate-50 text-xs uppercase tracking-wide text-slate-500">
                <tr>
                  <th className="px-4 py-3 font-semibold">{text("Tài khoản", "Account")}</th>
                  <th className="px-4 py-3 font-semibold">{text("Trạng thái", "Status")}</th>
                  <th className="px-4 py-3 font-semibold">{text("Vai trò", "Role")}</th>
                  <th className="px-4 py-3 font-semibold">{text("Ngày tạo", "Created")}</th>
                  <th className="px-4 py-3 font-semibold">{text("Đăng nhập cuối", "Last sign-in")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {usersQuery.data?.content.map((user) => (
                  <tr key={user.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <button type="button" onClick={() => { setSelectedId(user.id); setActionError(""); }} className="text-left">
                        <span className="block font-medium text-blue-700 hover:underline">{user.email}</span>
                        <span className="mt-0.5 block text-xs text-slate-500">{user.displayName}</span>
                      </button>
                    </td>
                    <td className="px-4 py-3"><StatusBadge status={user.status} /></td>
                    <td className="px-4 py-3"><RoleBadge role={user.platformRole} /></td>
                    <td className="px-4 py-3 text-slate-600">{formatDate(user.createdAt, language)}</td>
                    <td className="px-4 py-3 text-slate-600">{formatDate(user.lastLoginAt, language)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {usersQuery.data && (
          <footer className="flex flex-col gap-3 border-t border-slate-200 px-4 py-3 sm:flex-row sm:items-center sm:justify-between">
            <span className="text-sm text-slate-500">{text("Trang", "Page")} {filters.page + 1} / {Math.max(usersQuery.data.totalPages, 1)}</span>
            <div className="flex gap-2">
              <button type="button" disabled={filters.page === 0} onClick={() => updateFilter("page", String(filters.page - 1))} className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm disabled:cursor-not-allowed disabled:opacity-40">{text("Trước", "Previous")}</button>
              <button type="button" disabled={filters.page + 1 >= usersQuery.data.totalPages} onClick={() => updateFilter("page", String(filters.page + 1))} className="rounded-lg border border-slate-300 px-3 py-1.5 text-sm disabled:cursor-not-allowed disabled:opacity-40">{text("Tiếp", "Next")}</button>
            </div>
          </footer>
        )}
      </div>

      {selectedId && (
        <div className="fixed inset-0 z-40 flex justify-end bg-slate-950/40" onMouseDown={(event) => { if (event.target === event.currentTarget) setSelectedId(null); }}>
          <aside role="dialog" aria-modal="true" aria-labelledby="user-drawer-title" className="h-full w-full max-w-xl overflow-y-auto bg-white p-5 shadow-2xl sm:p-7">
            <div className="flex items-start justify-between gap-4">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-blue-700">{text("Tài khoản nền tảng", "Platform account")}</p>
                <h2 id="user-drawer-title" className="mt-1 text-xl font-bold text-slate-950">{text("Chi tiết người dùng", "User details")}</h2>
              </div>
              <button type="button" onClick={() => setSelectedId(null)} aria-label={text("Đóng chi tiết", "Close details")} className="rounded-lg border px-3 py-1.5 text-sm">{text("Đóng", "Close")}</button>
            </div>
            {detailsQuery.isLoading ? (
              <p className="py-8 text-sm text-slate-500" role="status">{text("Đang tải chi tiết...", "Loading details...")}</p>
            ) : detailsQuery.isError ? (
              <p className="py-8 text-sm text-red-700">{errorMessage(detailsQuery.error, text("Không thể tải chi tiết người dùng.", "Could not load user details."), language)}</p>
            ) : details ? (
              <>
                <dl className="mt-6 grid grid-cols-1 gap-4 sm:grid-cols-2">
                  <Detail label="Email" value={details.email} />
                  <Detail label={text("Tên hiển thị", "Display name")} value={details.displayName} />
                  <Detail label={text("Trạng thái", "Status")} value={statusLabel(details.status, text)} />
                  <Detail label={text("Vai trò nền tảng", "Platform role")} value={roleLabel(details.platformRole, text)} />
                  <Detail label={text("Ngày tạo", "Created")} value={formatDate(details.createdAt, language)} />
                  <Detail label={text("Đăng nhập cuối", "Last sign-in")} value={formatDate(details.lastLoginAt, language)} />
                  <Detail label={text("Khóa lúc", "Locked at")} value={formatDate(details.lockedAt, language)} />
                  <Detail label={text("Refresh token còn hiệu lực", "Active refresh tokens")} value={String(details.activeRefreshTokenCount)} />
                  <div className="sm:col-span-2"><Detail label={text("Lý do khóa", "Lock reason")} value={details.lockedReason || "—"} /></div>
                </dl>
                {actionError && <p className="mt-5 rounded-lg bg-red-50 p-3 text-sm text-red-800" role="alert">{actionError}</p>}
                <div className="mt-7 flex flex-wrap gap-3">
                  {details.status === "LOCKED" ? (
                    <button type="button" disabled={actionDisabled || actionMutation.isPending} onClick={() => setUnlockDialogOpen(true)} className="rounded-lg bg-emerald-700 px-4 py-2 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">{text("Mở khóa", "Unlock")}</button>
                  ) : (
                    <button type="button" disabled={actionDisabled || actionMutation.isPending} onClick={() => { setLockReason(""); setActionError(""); setLockDialogOpen(true); }} className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">{text("Khóa tài khoản", "Lock account")}</button>
                  )}
                  {actionDisabled && <span className="self-center text-xs text-slate-500">{text("Không thể khóa hoặc mở khóa tài khoản của chính mình hoặc quản trị viên nền tảng.", "You cannot lock or unlock your own account or a platform administrator.")}</span>}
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
            <h2 id="lock-dialog-title" className="text-lg font-bold">{text("Khóa tài khoản", "Lock account")}</h2>
            <p className="mt-1 text-sm text-slate-500">{text(`Nhập lý do khóa cho ${details.email}.`, `Enter a reason for locking ${details.email}.`)}</p>
            <label className="mt-4 block text-sm font-medium">
              {text("Lý do", "Reason")} <span className="text-red-600">*</span>
              <textarea required maxLength={500} value={lockReason} onChange={(event) => setLockReason(event.target.value)} rows={4} className="mt-1.5 w-full rounded-lg border border-slate-300 p-3 font-normal" />
            </label>
            <p className="mt-1 text-right text-xs text-slate-500">{lockReason.length}/500</p>
            {actionError && <p className="mt-3 text-sm text-red-700" role="alert">{actionError}</p>}
            <div className="mt-5 flex justify-end gap-2">
              <button type="button" disabled={actionMutation.isPending} onClick={() => setLockDialogOpen(false)} className="rounded-lg border px-4 py-2 text-sm">{text("Hủy", "Cancel")}</button>
              <button type="submit" disabled={!lockReason.trim() || actionMutation.isPending} className="rounded-lg bg-red-700 px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{text("Xác nhận khóa", "Confirm lock")}</button>
            </div>
          </form>
        </div>
      )}

      <ConfirmDialog
        isOpen={unlockDialogOpen}
        title={text("Mở khóa tài khoản", "Unlock account")}
        message={text(`Bạn có chắc muốn mở khóa ${details?.email ?? "tài khoản này"}?`, `Are you sure you want to unlock ${details?.email ?? "this account"}?`)}
        confirmText={text("Mở khóa", "Unlock")}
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

function formatDate(value: string | null | undefined, language: "vi" | "en") {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : new Intl.DateTimeFormat(language === "vi" ? "vi-VN" : "en-US").format(date);
}

function errorMessage(error: unknown, fallback: string, language: "vi" | "en") {
  const normalized = normalizeError(error);
  if (normalized.status === 403) return language === "vi" ? "Bạn không có quyền xem dữ liệu này." : "You do not have permission to view this data.";
  return language === "vi" ? normalized.message || fallback : fallback;
}

function StatusBadge({ status }: { status: AdminUser["status"] }) {
  const { text } = useLanguage();
  const styles = status === "ACTIVE"
    ? "bg-emerald-50 text-emerald-700 ring-emerald-600/20"
    : status === "LOCKED"
      ? "bg-red-50 text-red-700 ring-red-600/20"
      : "bg-slate-100 text-slate-600 ring-slate-500/20";
  const label = status === "ACTIVE" ? text("Đang hoạt động", "Active") : status === "LOCKED" ? text("Đã khóa", "Locked") : text("Không hoạt động", "Inactive");
  return <span className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ring-1 ring-inset ${styles}`}>{label}</span>;
}

function statusLabel(status: AdminUser["status"], text: (vi: string, en: string) => string) {
  if (status === "ACTIVE") return text("Đang hoạt động", "Active");
  if (status === "LOCKED") return text("Đã khóa", "Locked");
  return text("Không hoạt động", "Inactive");
}

function roleLabel(role: PlatformRole, text: (vi: string, en: string) => string) {
  return role === "SYSTEM_ADMIN" ? text("Quản trị viên hệ thống", "System administrator") : text("Người dùng", "User");
}

function RoleBadge({ role }: { role: PlatformRole }) {
  const { text } = useLanguage();
  return <span className={`rounded px-2 py-1 text-xs font-semibold ${role === "SYSTEM_ADMIN" ? "bg-blue-50 text-blue-700" : "bg-slate-100 text-slate-600"}`}>{roleLabel(role, text)}</span>;
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div>
      <dt className="text-xs font-medium uppercase tracking-wide text-slate-500">{label}</dt>
      <dd className="mt-1 break-words text-sm text-slate-900">{value}</dd>
    </div>
  );
}
