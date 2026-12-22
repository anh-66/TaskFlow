import React, { useState, useEffect, useRef } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useMutation, useQueries, useQuery, useQueryClient } from "@tanstack/react-query";
import { organizationApi } from "../../api/organization";
import { notificationApi } from "../../api/notifications";
import { projectApi } from "../../api/project";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { useAuth } from "../../hooks/useAuth";
import { useUserNames } from "../../hooks/useUserNames";
import { DirectChatDialog } from "../chat/DirectChatDialog";
import { ReportIssueModal } from "../support/ReportIssueModal";
import { useLanguage } from "../../i18n/LanguageContext";

interface HeaderProps {
  onToggleSidebar: () => void;
}

export const Header: React.FC<HeaderProps> = ({ onToggleSidebar }) => {
  const { user } = useAuthStore();
  const { language, toggleLanguage, t } = useLanguage();
  const { logout } = useAuth();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [isDarkMode, setIsDarkMode] = useState(
    () => localStorage.getItem("taskflow_theme_preference") === "dark"
  );
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [invitationMessage, setInvitationMessage] = useState<string | null>(null);
  const [chatTargetUserId, setChatTargetUserId] = useState<string | null>(null);
  const [reportModalOpen, setReportModalOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);
  const notificationsRef = useRef<HTMLDivElement>(null);

  const {
    data: invitations = [],
    isLoading: isInvitationsLoading,
    isError: isInvitationsError,
    error: invitationsError,
    refetch: refetchInvitations,
  } = useQuery({
    queryKey: ["receivedInvitations", user?.id],
    queryFn: organizationApi.listReceivedInvitations,
    enabled: Boolean(user?.email),
    refetchInterval: 30_000,
  });

  const {
    data: notifications = [],
    isLoading: isNotificationsLoading,
    isError: isNotificationsError,
    error: notificationsError,
    refetch: refetchNotifications,
  } = useQuery({
    queryKey: ["notifications", user?.id],
    queryFn: notificationApi.list,
    enabled: Boolean(user?.id),
    refetchInterval: 10_000,
  });

  const { getName } = useUserNames(
    notifications
      .map((notification) => notification.senderUserId)
      .filter((id): id is string => Boolean(id))
  );

  const projectQueries = useQueries({
    queries: notifications.map((notification) => ({
      queryKey: ["project", notification.projectId],
      queryFn: () => projectApi.getById(notification.projectId!),
      enabled: notificationsOpen && Boolean(notification.projectId),
      staleTime: 60_000,
    })),
  });
  const organizationQueries = useQueries({
    queries: notifications.map((notification) => ({
      queryKey: ["organization", notification.organizationId],
      queryFn: () => organizationApi.getById(notification.organizationId!),
      enabled: notificationsOpen && Boolean(notification.organizationId),
      staleTime: 60_000,
    })),
  });

  const markNotificationReadMutation = useMutation({
    mutationFn: notificationApi.markAsRead,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["notifications", user?.id] });
    },
  });

  const acceptInvitationMutation = useMutation({
    mutationFn: (invitationId: string) =>
      organizationApi.acceptReceivedInvitation(invitationId),
    onSuccess: async () => {
      setInvitationMessage(t("inviteAccepted"));
      await Promise.all([
        queryClient.invalidateQueries({ queryKey: ["receivedInvitations", user?.id] }),
        queryClient.invalidateQueries({ queryKey: ["organizations"] }),
      ]);
    },
    onError: (error: unknown) => {
      setInvitationMessage(language === "vi" ? normalizeError(error).message || t("cannotAcceptInvite") : t("cannotAcceptInvite"));
    },
  });

  const rejectInvitationMutation = useMutation({
    mutationFn: (invitationId: string) =>
      organizationApi.rejectReceivedInvitation(invitationId),
    onSuccess: async () => {
      setInvitationMessage(t("inviteRejected"));
      await queryClient.invalidateQueries({
        queryKey: ["receivedInvitations", user?.id],
      });
    },
    onError: (error: unknown) => {
      setInvitationMessage(language === "vi" ? normalizeError(error).message || t("cannotRejectInvite") : t("cannotRejectInvite"));
    },
  });

  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      const target = event.target as Node;
      if (dropdownRef.current && !dropdownRef.current.contains(target)) {
        setDropdownOpen(false);
      }
      if (notificationsRef.current && !notificationsRef.current.contains(target)) {
        setNotificationsOpen(false);
      }
    };
    document.addEventListener("mousedown", handleClickOutside);
    return () => document.removeEventListener("mousedown", handleClickOutside);
  }, []);

  const handleLogout = async () => {
    setDropdownOpen(false);
    await logout();
  };
  const unreadCount =
    invitations.length + notifications.filter((notification) => !notification.readAt).length;

  return (
    <header className="h-16 bg-white border-b border-gray-200 px-4 flex items-center justify-between sticky top-0 z-30">
      <div className="flex items-center gap-3">
        {/* Nút toggle Sidebar trên Mobile */}
        <button
          type="button"
          onClick={onToggleSidebar}
          aria-label={t("openMenu")}
          className="p-2 rounded-md text-gray-500 hover:text-gray-700 hover:bg-gray-100 lg:hidden focus:outline-none focus:ring-2 focus:ring-blue-600"
        >
          <svg
            className="w-6 h-6"
            fill="none"
            stroke="currentColor"
            viewBox="0 0 24 24"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M4 6h16M4 12h16M4 18h16"
            />
          </svg>
        </button>

        <span className="font-semibold text-lg text-gray-800 lg:hidden">
          TaskFlow
        </span>
      </div>

      <div className="flex items-center gap-2">
        <button
          type="button"
          onClick={() => setReportModalOpen(true)}
          className="inline-flex rounded-lg border border-blue-200 px-2 py-2 text-xs font-medium text-blue-700 hover:bg-blue-50 sm:px-3 sm:text-sm"
        >
          <span className="sm:hidden">{t("report")}</span>
          <span className="hidden sm:inline">{t("reportIssue")}</span>
        </button>
        <button
          type="button"
          onClick={() => {
            const nextIsDarkMode = !isDarkMode;
            setIsDarkMode(nextIsDarkMode);
            document.documentElement.classList.toggle("dark", nextIsDarkMode);
            localStorage.setItem(
              "taskflow_theme_preference",
              nextIsDarkMode ? "dark" : "light"
            );
          }}
          aria-label={
            isDarkMode ? t("switchToLight") : t("switchToDark")
          }
          aria-pressed={isDarkMode}
          title={isDarkMode ? t("lightMode") : t("darkMode")}
          className="rounded-full p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700 focus:outline-none focus:ring-2 focus:ring-blue-600"
        >
          {isDarkMode ? (
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
              <circle cx="12" cy="12" r="4" strokeWidth={1.8} />
              <path strokeLinecap="round" strokeWidth={1.8} d="M12 2v2m0 16v2M4.93 4.93l1.42 1.42m11.3 11.3 1.42 1.42M2 12h2m16 0h2M4.93 19.07l1.42-1.42m11.3-11.3 1.42-1.42" />
            </svg>
          ) : (
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.8} d="M20.5 15.5A8.5 8.5 0 018.5 3.5 8.5 8.5 0 1020.5 15.5z" />
            </svg>
          )}
        </button>

        <div className="relative" ref={notificationsRef}>
          <button
            type="button"
            onClick={() => {
              setNotificationsOpen((open) => !open);
              setInvitationMessage(null);
            }}
            aria-label={`${t("notifications")}${unreadCount ? ` (${unreadCount})` : ""}`}
            aria-expanded={notificationsOpen}
            className="relative rounded-full p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700 focus:outline-none focus:ring-2 focus:ring-blue-600"
          >
            <svg className="h-6 w-6" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={1.8} d="M15 17h5l-1.4-1.4A2 2 0 0118 14.2V11a6 6 0 00-4.5-5.8V4a1.5 1.5 0 00-3 0v1.2A6 6 0 006 11v3.2a2 2 0 01-.6 1.4L4 17h5m6 0v1a3 3 0 01-6 0v-1m6 0H9" />
            </svg>
            {unreadCount > 0 && (
              <span className="absolute -right-0.5 -top-0.5 flex h-5 min-w-5 items-center justify-center rounded-full bg-red-600 px-1 text-[10px] font-bold text-white">
                {unreadCount > 9 ? "9+" : unreadCount}
              </span>
            )}
          </button>
          {notificationsOpen && (
            <div className="absolute right-0 z-50 mt-2 w-80 max-w-[calc(100vw-2rem)] overflow-hidden rounded-lg border border-gray-200 bg-white shadow-xl sm:w-96">
              <div className="border-b border-gray-100 px-4 py-3">
                <h2 className="font-semibold text-gray-900">{t("notifications")}</h2>
                <p className="text-xs text-gray-500">{t("notificationsSummary")}</p>
              </div>
              {invitationMessage && (
                <p role="status" className="border-b border-green-100 bg-green-50 px-4 py-2 text-sm text-green-700">
                  {invitationMessage}
                </p>
              )}
              {isInvitationsLoading || isNotificationsLoading ? (
                <p className="px-4 py-6 text-center text-sm text-gray-500">{t("loadingNotifications")}</p>
              ) : (
                <div className="max-h-96 divide-y divide-gray-100 overflow-y-auto">
                  {(isInvitationsError || isNotificationsError) && (
                    <div role="alert" className="border-b border-red-100 bg-red-50 px-4 py-3 text-sm text-red-700">
                      <p>
                        {isInvitationsError
                          ? `${t("cannotLoadInvitations")}${language === "vi" && normalizeError(invitationsError).message ? `: ${normalizeError(invitationsError).message}` : ""}`
                          : `${t("cannotLoadNotifications")}${language === "vi" && normalizeError(notificationsError).message ? `: ${normalizeError(notificationsError).message}` : ""}`}
                      </p>
                      <button
                        type="button"
                        onClick={() => {
                          if (isInvitationsError) void refetchInvitations();
                          if (isNotificationsError) void refetchNotifications();
                        }}
                        className="mt-2 font-medium underline"
                      >
                        {t("retry")}
                      </button>
                    </div>
                  )}
                  {notifications.map((notification, index) => {
                    if (notification.type === "DIRECT_MESSAGE") {
                      return (
                        <div key={notification.id} className="px-4 py-3">
                          <p className="text-sm text-gray-800">
                            {t("messageFrom")} {" "}
                            <strong>{getName(notification.senderUserId)}</strong>
                          </p>
                          <p className="mt-1 text-xs text-gray-500">
                            {new Date(notification.createdAt).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}
                            {notification.readAt ? ` · ${t("read")}` : ` · ${t("unread")}`}
                          </p>
                          <button
                            type="button"
                            disabled={!notification.senderUserId}
                            onClick={() => {
                              if (!notification.senderUserId) return;
                              if (!notification.readAt) {
                                markNotificationReadMutation.mutate(notification.id);
                              }
                              setChatTargetUserId(notification.senderUserId);
                              setNotificationsOpen(false);
                            }}
                            className="mt-2 text-xs font-medium text-blue-700 hover:text-blue-900 disabled:opacity-50"
                          >
                            {t("viewMessage")}
                          </button>
                        </div>
                      );
                    }

                    const project = projectQueries[index]?.data;
                    const organization = organizationQueries[index]?.data;

                    if (notification.type === "PROJECT_MEMBER_ADDED") {
                      return (
                        <div key={notification.id} className="px-4 py-3">
                          <p className="text-sm text-gray-800">
                            {notification.senderUserId && (
                              <>
                                <strong>{getName(notification.senderUserId)}</strong>{" "}
                              </>
                            )}
                            {t("addedYouToProject")} {" "}
                            <strong>{project?.name ?? notification.message ?? t("loading")}</strong>.
                          </p>
                          <p className="mt-1 text-xs text-gray-500">
                            {new Date(notification.createdAt).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}
                            {notification.readAt ? ` · ${t("read")}` : ` · ${t("unread")}`}
                          </p>
                          <button
                            type="button"
                            disabled={!notification.projectId}
                            onClick={() => {
                              if (!notification.projectId) return;
                              if (!notification.readAt) {
                                markNotificationReadMutation.mutate(notification.id);
                              }
                              setNotificationsOpen(false);
                              navigate(`/projects/${notification.projectId}`);
                            }}
                            className="mt-2 text-xs font-medium text-blue-700 hover:text-blue-900 disabled:opacity-50"
                          >
                            {t("viewProject")}
                          </button>
                        </div>
                      );
                    }

                    if (notification.type === "TASK_STATUS_CHANGED") {
                      const statusLabels: Record<string, string> = {
                        TODO: t("todo"),
                        IN_PROGRESS: t("inProgress"),
                        REVIEW: t("review"),
                        DONE: t("done"),
                      };
                      const [fromRaw, toRaw] = (notification.message || "").split("->");
                      const transitionText =
                        fromRaw && toRaw
                          ? ` ${t("from")} ${statusLabels[fromRaw] ?? fromRaw} ${t("to")} ${statusLabels[toRaw] ?? toRaw}`
                          : "";
                      return (
                        <div key={notification.id} className="px-4 py-3">
                          <p className="text-sm text-gray-800">
                            {notification.senderUserId && (
                              <>
                                <strong>{getName(notification.senderUserId)}</strong>{" "}
                              </>
                            )}
                            {t("changedTaskStatus")} <strong>{notification.taskName}</strong>
                            {transitionText}.
                          </p>
                          <p className="mt-1 text-xs text-gray-500">
                            {new Date(notification.createdAt).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}
                            {notification.readAt ? ` · ${t("read")}` : ` · ${t("unread")}`}
                          </p>
                          <button
                            type="button"
                            disabled={!notification.taskId || !notification.projectId}
                            onClick={() => {
                              if (!notification.taskId || !notification.projectId) return;
                              if (!notification.readAt) {
                                markNotificationReadMutation.mutate(notification.id);
                              }
                              setNotificationsOpen(false);
                              navigate(
                                `/projects/${notification.projectId}?taskId=${notification.taskId}`
                              );
                            }}
                            className="mt-2 text-xs font-medium text-blue-700 hover:text-blue-900 disabled:opacity-50"
                          >
                            {t("viewTask")}
                          </button>
                        </div>
                      );
                    }

                    if (notification.type === "COMMENT_MENTION") {
                      return (
                        <div key={notification.id} className="px-4 py-3">
                          <p className="text-sm text-gray-800">
                            <strong>{getName(notification.senderUserId)}</strong> {t("mentionedYou")} {t("comment")}
                            {notification.message ? `: "${notification.message}"` : "."}
                          </p>
                          <p className="mt-1 text-xs text-gray-500">
                            {new Date(notification.createdAt).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}
                            {notification.readAt ? ` · ${t("read")}` : ` · ${t("unread")}`}
                          </p>
                          <button
                            type="button"
                            disabled={!notification.taskId || !notification.projectId}
                            onClick={() => {
                              if (!notification.taskId || !notification.projectId) return;
                              if (!notification.readAt) {
                                markNotificationReadMutation.mutate(notification.id);
                              }
                              setNotificationsOpen(false);
                              navigate(
                                `/projects/${notification.projectId}?taskId=${notification.taskId}`
                              );
                            }}
                            className="mt-2 text-xs font-medium text-blue-700 hover:text-blue-900 disabled:opacity-50"
                          >
                            {t("viewTask")}
                          </button>
                        </div>
                      );
                    }

                    if (notification.type === "TASK_DUE_SOON") {
                      return (
                        <div key={notification.id} className="px-4 py-3">
                          <p className="text-sm text-gray-800">
                            Task <strong>{notification.taskName}</strong> {t("taskDueSoon")}
                            {notification.message ? ` (${notification.message})` : ""}.
                          </p>
                          <p className="mt-1 text-xs text-gray-500">
                            {new Date(notification.createdAt).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}
                            {notification.readAt ? ` · ${t("read")}` : ` · ${t("unread")}`}
                          </p>
                          <button
                            type="button"
                            disabled={!notification.taskId || !notification.projectId}
                            onClick={() => {
                              if (!notification.taskId || !notification.projectId) return;
                              if (!notification.readAt) {
                                markNotificationReadMutation.mutate(notification.id);
                              }
                              setNotificationsOpen(false);
                              navigate(
                                `/projects/${notification.projectId}?taskId=${notification.taskId}`
                              );
                            }}
                            className="mt-2 text-xs font-medium text-blue-700 hover:text-blue-900 disabled:opacity-50"
                          >
                            {t("viewTask")}
                          </button>
                        </div>
                      );
                    }

                    return (
                      <div key={notification.id} className="px-4 py-3">
                        <p className="text-sm text-gray-800">
                          {t("assignedTask")} <strong>{notification.taskName}</strong> {t("inProject")} {" "}
                          <strong>{project?.name ?? t("loading")}</strong> {t("inOrganization")} {" "}
                          <strong>{organization?.name ?? t("loading")}</strong>.
                        </p>
                        <p className="mt-1 text-xs text-gray-500">
                          {new Date(notification.createdAt).toLocaleString(language === "vi" ? "vi-VN" : "en-US")}
                          {notification.readAt ? ` · ${t("read")}` : ` · ${t("unread")}`}
                        </p>
                        <button
                          type="button"
                          disabled={!notification.taskId || !notification.projectId}
                          onClick={() => {
                            if (!notification.taskId || !notification.projectId) return;
                            if (!notification.readAt) {
                              markNotificationReadMutation.mutate(notification.id);
                            }
                            setNotificationsOpen(false);
                            navigate(
                              `/projects/${notification.projectId}?taskId=${notification.taskId}`
                            );
                          }}
                          className="mt-2 text-xs font-medium text-blue-700 hover:text-blue-900 disabled:opacity-50"
                        >
                          {t("viewTask")}
                        </button>
                      </div>
                    );
                  })}
                  {invitations.map((invitation) => (
                    <div key={invitation.id} className="px-4 py-3">
                      <p className="text-sm text-gray-800">
                        {t("invitedTo")} <strong>{invitation.organizationName}</strong> {t("asRole")} {" "}
                        <strong>{invitation.role === "MEMBER" ? t("member") : invitation.role}</strong>.
                      </p>
                      <p className="mt-1 text-xs text-gray-500">
                        {t("expiresAt")} {new Date(invitation.expiresAt).toLocaleDateString(language === "vi" ? "vi-VN" : "en-US")}
                      </p>
                      <div className="mt-3 flex justify-end gap-2">
                        <button
                          type="button"
                          disabled={acceptInvitationMutation.isPending || rejectInvitationMutation.isPending}
                          onClick={() => acceptInvitationMutation.mutate(invitation.id)}
                          className="rounded bg-blue-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-800 disabled:opacity-50"
                        >
                          {t("accept")}
                        </button>
                        <button
                          type="button"
                          disabled={acceptInvitationMutation.isPending || rejectInvitationMutation.isPending}
                          onClick={() => rejectInvitationMutation.mutate(invitation.id)}
                          className="rounded border border-gray-300 px-3 py-1.5 text-xs font-medium text-gray-700 hover:bg-gray-50 disabled:opacity-50"
                        >
                          {t("reject")}
                        </button>
                      </div>
                    </div>
                  ))}
                  {!isInvitationsError &&
                    !isNotificationsError &&
                    invitations.length === 0 &&
                    notifications.length === 0 && (
                      <p className="px-4 py-6 text-center text-sm text-gray-500">
                        {t("noNewNotifications")}
                      </p>
                    )}
                </div>
              )}
            </div>
          )}
        </div>

        <button
          type="button"
          onClick={toggleLanguage}
          aria-label={t("switchLanguage")}
          aria-pressed={language === "en"}
          title={t("switchLanguage")}
          className="inline-flex items-center gap-1 rounded-full p-2 text-gray-500 hover:bg-gray-100 hover:text-gray-700 focus:outline-none focus:ring-2 focus:ring-blue-600"
        >
          <svg className="h-5 w-5" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="12" cy="12" r="9" strokeWidth={1.8} />
            <path strokeLinecap="round" strokeWidth={1.8} d="M3 12h18M12 3a15 15 0 010 18M12 3a15 15 0 000 18" />
          </svg>
          <span className="text-[10px] font-bold">{language.toUpperCase()}</span>
        </button>

        {/* User menu */}
        <div className="relative" ref={dropdownRef}>
        <button
          type="button"
          onClick={() => setDropdownOpen((prev) => !prev)}
          className="flex items-center gap-2 p-1.5 rounded-full hover:bg-gray-100 focus:outline-none focus:ring-2 focus:ring-blue-600 transition"
          aria-haspopup="true"
          aria-expanded={dropdownOpen}
        >
          <div className="w-8 h-8 overflow-hidden rounded-full bg-blue-700 text-white flex items-center justify-center font-bold text-sm">
            {user?.avatarUrl ? (
              <img src={user.avatarUrl} alt="" className="h-full w-full object-cover" />
            ) : (
              user?.displayName ? user.displayName.charAt(0).toUpperCase() : "U"
            )}
          </div>
          <span className="text-sm font-medium text-gray-700 hidden sm:block max-w-[150px] truncate">
            {user?.displayName || t("user")}
          </span>
          <svg
            className="w-4 h-4 text-gray-500 hidden sm:block"
            fill="none"
            stroke="currentColor"
            viewBox="0 0 24 24"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={2}
              d="M19 9l-7 7-7-7"
            />
          </svg>
        </button>

        {dropdownOpen && (
          <div className="absolute right-0 mt-2 w-48 bg-white rounded-md shadow-lg py-1 border border-gray-100 ring-1 ring-black ring-opacity-5 z-50">
            <div className="px-4 py-2 border-b border-gray-100">
              <p className="text-xs text-gray-500">{t("signedInAs")}</p>
              <p className="text-sm font-semibold text-gray-800 truncate">
                {user?.displayName}
              </p>
              {user?.email && (
                <p className="text-xs text-gray-500 truncate">{user.email}</p>
              )}
            </div>

            <Link
              to="/profile"
              onClick={() => setDropdownOpen(false)}
              className="block px-4 py-2 text-sm text-gray-700 hover:bg-gray-100"
            >
              {t("profile")}
            </Link>

            {user?.platformRole === "SYSTEM_ADMIN" && (
              <Link
                to="/admin"
                onClick={() => setDropdownOpen(false)}
                className="block px-4 py-2 text-sm font-medium text-indigo-700 hover:bg-indigo-50"
              >
                {t("systemAdmin")}
              </Link>
            )}

            <button
              type="button"
              onClick={handleLogout}
              className="w-full text-left px-4 py-2 text-sm text-red-600 hover:bg-red-50"
            >
              {t("logout")}
            </button>
          </div>
        )}
      </div>
      </div>
      {chatTargetUserId && (
      <DirectChatDialog
        otherUserId={chatTargetUserId}
        otherUserName={getName(chatTargetUserId)}
        onClose={() => setChatTargetUserId(null)}
      />
      )}
      <ReportIssueModal isOpen={reportModalOpen} onClose={() => setReportModalOpen(false)} />
    </header>
  );
};
