import { useState, type FC } from "react";
import { useAuthStore } from "../../store/auth";
import { DirectChatDialog } from "./DirectChatDialog";
import { useLanguage } from "../../i18n/LanguageContext";

interface MemberChatLauncherProps {
  userId: string;
  displayName: string;
}

export const MemberChatLauncher: FC<MemberChatLauncherProps> = ({
  userId,
  displayName,
}) => {
  const currentUserId = useAuthStore((state) => state.user?.id);
  const { text } = useLanguage();
  const [menuOpen, setMenuOpen] = useState(false);
  const [chatOpen, setChatOpen] = useState(false);
  const initials = displayName.charAt(0).toUpperCase();

  if (userId === currentUserId) {
    return (
      <div
        aria-hidden="true"
        className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-blue-100 text-xs font-semibold text-blue-800"
      >
        {initials}
      </div>
    );
  }

  return (
    <>
      <div className="relative shrink-0">
        <button
          type="button"
          aria-label={text(`Tùy chọn chat với ${displayName}`, `Chat options for ${displayName}`)}
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((open) => !open)}
          className="flex h-8 w-8 items-center justify-center rounded-full bg-blue-100 text-xs font-semibold text-blue-800 hover:bg-blue-200 focus:outline-none focus:ring-2 focus:ring-blue-600"
        >
          {initials}
        </button>
        {menuOpen && (
          <div className="absolute left-0 top-full z-30 mt-2 w-48 rounded-lg border border-gray-200 bg-white p-2 shadow-lg">
            <p className="truncate px-2 py-1 text-xs text-gray-500">{displayName}</p>
            <button
              type="button"
              onClick={() => {
                setMenuOpen(false);
                setChatOpen(true);
              }}
              className="w-full rounded-md px-2 py-2 text-left text-sm font-medium text-blue-800 hover:bg-blue-50"
            >
              Chat
            </button>
          </div>
        )}
      </div>
      {chatOpen && (
        <DirectChatDialog
          otherUserId={userId}
          otherUserName={displayName}
          onClose={() => setChatOpen(false)}
        />
      )}
    </>
  );
};
