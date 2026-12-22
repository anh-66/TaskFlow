import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";

export type Language = "vi" | "en";

const STORAGE_KEY = "taskflow_language";

const messages = {
  vi: {
    switchLanguage: "Chuyển sang tiếng Anh",
    openMenu: "Mở danh mục",
    closeMenu: "Đóng danh mục",
    report: "Báo cáo",
    reportIssue: "Báo cáo sự cố",
    switchToLight: "Chuyển sang chế độ sáng",
    switchToDark: "Chuyển sang chế độ tối",
    lightMode: "Chế độ sáng",
    darkMode: "Chế độ tối",
    notifications: "Thông báo",
    notificationsSummary: "Lời mời, tin nhắn và cập nhật công việc dành cho bạn",
    loadingNotifications: "Đang tải thông báo...",
    cannotLoadInvitations: "Không thể tải lời mời",
    cannotLoadNotifications: "Không thể tải thông báo",
    retry: "Thử tải lại",
    messageFrom: "Có tin nhắn từ",
    addedYouToProject: "đã thêm bạn vào dự án",
    loading: "đang tải...",
    changedTaskStatus: "đã chuyển trạng thái task",
    todo: "Cần làm",
    inProgress: "Đang thực hiện",
    review: "Đang duyệt",
    done: "Hoàn thành",
    from: "từ",
    to: "sang",
    mentionedYou: "đã nhắc đến bạn trong",
    comment: "bình luận",
    taskDueSoon: "sắp đến hạn",
    assignedTask: "Bạn được giao task",
    inProject: "trong dự án",
    inOrganization: "thuộc tổ chức",
    invitedTo: "Bạn được mời tham gia",
    asRole: "với vai trò",
    member: "Thành viên",
    expiresAt: "Hết hạn:",
    accept: "Chấp nhận",
    reject: "Từ chối",
    noNewNotifications: "Bạn chưa có thông báo mới.",
    inviteAccepted: "Đã chấp nhận lời mời tham gia tổ chức.",
    cannotAcceptInvite: "Không thể chấp nhận lời mời.",
    inviteRejected: "Đã từ chối lời mời.",
    cannotRejectInvite: "Không thể từ chối lời mời.",
    read: "Đã đọc",
    unread: "Chưa đọc",
    viewMessage: "Xem tin nhắn",
    viewProject: "Xem dự án",
    viewTask: "Xem task",
    user: "Người dùng",
    signedInAs: "Đăng nhập với",
    profile: "Hồ sơ",
    personalProfile: "Hồ sơ cá nhân",
    systemAdmin: "Quản trị hệ thống",
    logout: "Đăng xuất",
    currentOrganization: "Tổ chức hiện tại",
    createOrganization: "Tạo tổ chức mới",
    new: "Mới",
    loadingOrganizations: "Đang tải tổ chức...",
    organizationsError: "Lỗi tải tổ chức",
    noOrganizations: "Chưa có tổ chức nào",
    createFirstOrganization: "+ Tạo tổ chức đầu tiên",
    mainMenu: "Menu chính",
    home: "Trang chủ",
    myOrganizations: "Tổ chức của tôi",
    organizationMembers: "Thành viên tổ chức",
    projects: "Dự án",
    loadingProjects: "Đang tải dự án...",
    projectsError: "Lỗi tải dự án",
    selectOrganization: "Chưa chọn tổ chức",
    noProjects: "Chưa có dự án nào",
    support: "Hỗ trợ TaskFlow",
    reportDialogTitle: "Báo cáo sự cố",
    reportDialogHint: "Chỉ gửi thông tin bạn muốn đội ngũ hỗ trợ xem.",
    closeReport: "Đóng báo cáo",
    reportType: "Loại báo cáo",
    bug: "Lỗi (BUG)",
    feedback: "Góp ý (FEEDBACK)",
    abuse: "Lạm dụng (ABUSE)",
    other: "Khác (OTHER)",
    title: "Tiêu đề",
    description: "Mô tả",
    attachContext: "Đính kèm URL hiện tại và mã tổ chức/dự án nếu có",
    cancel: "Hủy",
    sending: "Đang gửi...",
    sendReport: "Gửi báo cáo",
    reportSent: "Đã gửi báo cáo sự cố.",
    reportLimit: "Bạn đã đạt giới hạn 10 báo cáo trong 24 giờ. Vui lòng thử lại sau.",
    reportAuthError: "Phiên đăng nhập không thể gửi báo cáo. Vui lòng đăng nhập lại.",
    reportSendError: "Không thể gửi báo cáo. Vui lòng thử lại.",
  },
  en: {
    switchLanguage: "Switch to Vietnamese",
    openMenu: "Open navigation",
    closeMenu: "Close navigation",
    report: "Report",
    reportIssue: "Report an issue",
    switchToLight: "Switch to light mode",
    switchToDark: "Switch to dark mode",
    lightMode: "Light mode",
    darkMode: "Dark mode",
    notifications: "Notifications",
    notificationsSummary: "Invitations, messages, and work updates for you",
    loadingNotifications: "Loading notifications...",
    cannotLoadInvitations: "Could not load invitations",
    cannotLoadNotifications: "Could not load notifications",
    retry: "Try again",
    messageFrom: "You have a message from",
    addedYouToProject: "added you to the project",
    loading: "loading...",
    changedTaskStatus: "changed the status of task",
    todo: "To do",
    inProgress: "In progress",
    review: "In review",
    done: "Done",
    from: "from",
    to: "to",
    mentionedYou: "mentioned you in a",
    comment: "comment",
    taskDueSoon: "is due soon",
    assignedTask: "You were assigned task",
    inProject: "in project",
    inOrganization: "in organization",
    invitedTo: "You were invited to",
    asRole: "as",
    member: "Member",
    expiresAt: "Expires:",
    accept: "Accept",
    reject: "Decline",
    noNewNotifications: "You have no new notifications.",
    inviteAccepted: "Invitation accepted.",
    cannotAcceptInvite: "Could not accept the invitation.",
    inviteRejected: "Invitation declined.",
    cannotRejectInvite: "Could not decline the invitation.",
    read: "Read",
    unread: "Unread",
    viewMessage: "View message",
    viewProject: "View project",
    viewTask: "View task",
    user: "User",
    signedInAs: "Signed in as",
    profile: "Profile",
    personalProfile: "Personal profile",
    systemAdmin: "System administration",
    logout: "Sign out",
    currentOrganization: "Current organization",
    createOrganization: "Create an organization",
    new: "New",
    loadingOrganizations: "Loading organizations...",
    organizationsError: "Could not load organizations",
    noOrganizations: "No organizations yet",
    createFirstOrganization: "+ Create your first organization",
    mainMenu: "Main menu",
    home: "Home",
    myOrganizations: "My organizations",
    organizationMembers: "Organization members",
    projects: "Projects",
    loadingProjects: "Loading projects...",
    projectsError: "Could not load projects",
    selectOrganization: "No organization selected",
    noProjects: "No projects yet",
    support: "TaskFlow support",
    reportDialogTitle: "Report an issue",
    reportDialogHint: "Only include information you want the support team to see.",
    closeReport: "Close report",
    reportType: "Report type",
    bug: "Bug",
    feedback: "Feedback",
    abuse: "Abuse",
    other: "Other",
    title: "Title",
    description: "Description",
    attachContext: "Attach the current URL and organization/project IDs when available",
    cancel: "Cancel",
    sending: "Sending...",
    sendReport: "Send report",
    reportSent: "Issue report sent.",
    reportLimit: "You have reached the limit of 10 reports in 24 hours. Please try again later.",
    reportAuthError: "Your session cannot submit reports. Please sign in again.",
    reportSendError: "Could not send the report. Please try again.",
  },
} as const;

export type TranslationKey = keyof typeof messages.vi;

interface LanguageContextValue {
  language: Language;
  toggleLanguage: () => void;
  t: (key: TranslationKey) => string;
  text: (vietnamese: string, english: string) => string;
}

const readLanguage = (): Language => {
  if (typeof window === "undefined") return "vi";
  return window.localStorage.getItem(STORAGE_KEY) === "en" ? "en" : "vi";
};

const fallbackContext: LanguageContextValue = {
  language: "vi",
  toggleLanguage: () => undefined,
  t: (key) => messages.vi[key],
  text: (vietnamese) => vietnamese,
};

const LanguageContext = createContext<LanguageContextValue>(fallbackContext);

export const LanguageProvider = ({ children }: { children: ReactNode }) => {
  const [language, setLanguage] = useState<Language>(readLanguage);

  useEffect(() => {
    window.localStorage.setItem(STORAGE_KEY, language);
    document.documentElement.lang = language;
  }, [language]);

  const value = useMemo<LanguageContextValue>(
    () => ({
      language,
      toggleLanguage: () => setLanguage((current) => (current === "vi" ? "en" : "vi")),
      t: (key) => messages[language][key],
      text: (vietnamese, english) => (language === "vi" ? vietnamese : english),
    }),
    [language]
  );

  return <LanguageContext.Provider value={value}>{children}</LanguageContext.Provider>;
};

export const useLanguage = () => useContext(LanguageContext);
