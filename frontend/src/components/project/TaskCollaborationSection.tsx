import React, { useMemo, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { collaborationApi } from "../../api/collaboration";
import { projectApi } from "../../api/project";
import { normalizeError } from "../../api/client";
import { useAuthStore } from "../../store/auth";
import { useUserNames } from "../../hooks/useUserNames";
import type { TaskComment } from "../../types";
import { useLanguage } from "../../i18n/LanguageContext";

interface TaskCollaborationSectionProps {
  taskId: string;
  projectId: string;
  canManageAllTasks: boolean;
}

type CollabTab = "comments" | "attachments" | "activities";

const MAX_ATTACHMENT_BYTES = 5 * 1024 * 1024;

const formatDateTime = (value: string, language: "vi" | "en"): string => {
  const normalized = value.endsWith("Z") ? value : `${value}Z`;
  const date = new Date(normalized);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString(language === "vi" ? "vi-VN" : "en-US", {
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
};

const formatFileSize = (bytes: number): string => {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
};

const ACTION_BADGES: Record<string, { label: string; className: string }> = {
  COMMENT_CREATED: {
    label: "Bình luận",
    className: "bg-blue-50 text-blue-700 border-blue-200",
  },
  COMMENT_REPLIED: {
    label: "Trả lời",
    className: "bg-indigo-50 text-indigo-700 border-indigo-200",
  },
  COMMENT_UPDATED: {
    label: "Chỉnh sửa",
    className: "bg-amber-50 text-amber-700 border-amber-200",
  },
  COMMENT_DELETED: {
    label: "Xóa bình luận",
    className: "bg-red-50 text-red-700 border-red-200",
  },
  ATTACHMENT_UPLOADED: {
    label: "Đính kèm tệp",
    className: "bg-emerald-50 text-emerald-700 border-emerald-200",
  },
  ATTACHMENT_DELETED: {
    label: "Xóa tệp",
    className: "bg-rose-50 text-rose-700 border-rose-200",
  },
};

export const TaskCollaborationSection: React.FC<TaskCollaborationSectionProps> = ({
  taskId,
  projectId,
  canManageAllTasks,
}) => {
  const { language, text } = useLanguage();
  const queryClient = useQueryClient();
  const currentUser = useAuthStore((s) => s.user);
  const [activeTab, setActiveTab] = useState<CollabTab>("comments");
  const [newComment, setNewComment] = useState("");
  const [mentionedUserIds, setMentionedUserIds] = useState<string[]>([]);
  const [showMentionPicker, setShowMentionPicker] = useState(false);
  const [replyingToId, setReplyingToId] = useState<string | null>(null);
  const [replyContent, setReplyContent] = useState("");
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editContent, setEditContent] = useState("");
  const [collabError, setCollabError] = useState<string | null>(null);

  const { data: projectMembers = [] } = useQuery({
    queryKey: ["projectMembers", projectId],
    queryFn: () => projectApi.listMembers(projectId),
    enabled: Boolean(projectId),
  });

  const {
    data: comments = [],
    isLoading: isLoadingComments,
  } = useQuery({
    queryKey: ["taskComments", taskId],
    queryFn: () => collaborationApi.listComments(taskId),
    enabled: Boolean(taskId),
  });

  const {
    data: attachments = [],
    isLoading: isLoadingAttachments,
  } = useQuery({
    queryKey: ["taskAttachments", taskId],
    queryFn: () => collaborationApi.listAttachments(taskId),
    enabled: Boolean(taskId),
  });

  const {
    data: activities = [],
    isLoading: isLoadingActivities,
  } = useQuery({
    queryKey: ["taskActivities", taskId],
    queryFn: () => collaborationApi.listActivities(taskId),
    enabled: Boolean(taskId),
  });

  const allUserIds = useMemo(() => {
    const ids: string[] = [];
    comments.forEach((c) => ids.push(c.authorUserId));
    attachments.forEach((a) => ids.push(a.uploadedBy));
    activities.forEach((act) => ids.push(act.actorUserId));
    projectMembers.forEach((m) => ids.push(m.userId));
    return ids;
  }, [comments, attachments, activities, projectMembers]);

  const { getName } = useUserNames(allUserIds);

  const invalidateAll = () => {
    queryClient.invalidateQueries({ queryKey: ["taskComments", taskId] });
    queryClient.invalidateQueries({ queryKey: ["taskAttachments", taskId] });
    queryClient.invalidateQueries({ queryKey: ["taskActivities", taskId] });
  };

  const createCommentMutation = useMutation({
    mutationFn: (payload: {
      content: string;
      parentCommentId?: string | null;
      mentionedUserIds?: string[];
      projectId?: string;
    }) => collaborationApi.createComment(taskId, payload),
    onSuccess: (_data, variables) => {
      setCollabError(null);
      if (variables.parentCommentId) {
        setReplyingToId(null);
        setReplyContent("");
      } else {
        setNewComment("");
        setMentionedUserIds([]);
        setShowMentionPicker(false);
      }
      invalidateAll();
    },
    onError: (err: unknown) => {
      setCollabError(language === "vi" ? normalizeError(err).message || "Không thể gửi bình luận." : "Could not post the comment.");
    },
  });

  const updateCommentMutation = useMutation({
    mutationFn: ({ commentId, content }: { commentId: string; content: string }) =>
      collaborationApi.updateComment(commentId, { content }),
    onSuccess: () => {
      setCollabError(null);
      setEditingId(null);
      setEditContent("");
      invalidateAll();
    },
    onError: (err: unknown) => {
      setCollabError(language === "vi" ? normalizeError(err).message || "Không thể chỉnh sửa bình luận." : "Could not update the comment.");
    },
  });

  const deleteCommentMutation = useMutation({
    mutationFn: (commentId: string) => collaborationApi.deleteComment(commentId),
    onSuccess: () => {
      setCollabError(null);
      invalidateAll();
    },
    onError: (err: unknown) => {
      setCollabError(language === "vi" ? normalizeError(err).message || "Không thể xóa bình luận." : "Could not delete the comment.");
    },
  });

  const uploadAttachmentMutation = useMutation({
    mutationFn: (file: File) => collaborationApi.uploadAttachment(taskId, file),
    onSuccess: () => {
      setCollabError(null);
      invalidateAll();
    },
    onError: (err: unknown) => {
      setCollabError(language === "vi" ? normalizeError(err).message || "Không thể tải lên tệp đính kèm." : "Could not upload the attachment.");
    },
  });

  const deleteAttachmentMutation = useMutation({
    mutationFn: (attachmentId: string) =>
      collaborationApi.deleteAttachment(attachmentId),
    onSuccess: () => {
      setCollabError(null);
      invalidateAll();
    },
    onError: (err: unknown) => {
      setCollabError(language === "vi" ? normalizeError(err).message || "Không thể xóa tệp đính kèm." : "Could not delete the attachment.");
    },
  });

  const { topLevelComments, repliesByParent } = useMemo(() => {
    const top: TaskComment[] = [];
    const replies: Record<string, TaskComment[]> = {};
    for (const comment of comments) {
      if (!comment.parentCommentId) {
        top.push(comment);
      } else {
        if (!replies[comment.parentCommentId]) {
          replies[comment.parentCommentId] = [];
        }
        replies[comment.parentCommentId].push(comment);
      }
    }
    return { topLevelComments: top, repliesByParent: replies };
  }, [comments]);

  const handleFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = "";
    if (!file) return;
    setCollabError(null);
    if (file.size > MAX_ATTACHMENT_BYTES) {
      setCollabError(text("Kích thước tệp đính kèm tối đa 5 MB.", "Attachments must be 5 MB or smaller."));
      return;
    }
    uploadAttachmentMutation.mutate(file);
  };

  const renderCommentItem = (comment: TaskComment, isReply = false) => {
    const isAuthor = currentUser?.id === comment.authorUserId;
    const canDelete = isAuthor || canManageAllTasks;
    const isEditing = editingId === comment.id;

    return (
      <div
        key={comment.id}
        className={`rounded-md border border-gray-200 p-3 ${
          isReply ? "bg-gray-50 ml-6" : "bg-white"
        }`}
      >
        <div className="flex items-center justify-between gap-2 text-xs text-gray-500">
          <div className="flex items-center gap-2">
            <span className="font-semibold text-gray-900">
              {getName(comment.authorUserId)}
            </span>
            <span>{formatDateTime(comment.createdAt, language)}</span>
            {comment.edited && (
              <span className="italic text-gray-400">({text("đã chỉnh sửa", "edited")})</span>
            )}
          </div>
          <div className="flex items-center gap-2">
            {!isReply && (
              <button
                type="button"
                onClick={() => {
                  setReplyingToId(replyingToId === comment.id ? null : comment.id);
                  setReplyContent("");
                }}
                className="text-blue-700 hover:underline font-medium"
              >
                {text("Trả lời", "Reply")}
              </button>
            )}
            {isAuthor && !isEditing && (
              <button
                type="button"
                onClick={() => {
                  setEditingId(comment.id);
                  setEditContent(comment.content);
                }}
                className="text-gray-600 hover:text-gray-900 font-medium"
              >
                {text("Chỉnh sửa", "Edit")}
              </button>
            )}
            {canDelete && (
              <button
                type="button"
                onClick={() => deleteCommentMutation.mutate(comment.id)}
                disabled={deleteCommentMutation.isPending}
                className="text-red-600 hover:text-red-800 font-medium disabled:opacity-50"
              >
                {text("Xóa", "Delete")}
              </button>
            )}
          </div>
        </div>

        {isEditing ? (
          <div className="mt-2 space-y-2">
            <textarea
              rows={2}
              value={editContent}
              onChange={(e) => setEditContent(e.target.value)}
              className="w-full rounded-md border border-gray-300 px-3 py-1.5 text-sm focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => {
                  setEditingId(null);
                  setEditContent("");
                }}
                className="px-2.5 py-1 text-xs rounded border border-gray-300 text-gray-700 hover:bg-gray-50"
              >
                {text("Hủy", "Cancel")}
              </button>
              <button
                type="button"
                disabled={!editContent.trim() || updateCommentMutation.isPending}
                onClick={() =>
                  updateCommentMutation.mutate({
                    commentId: comment.id,
                    content: editContent.trim(),
                  })
                }
                className="px-2.5 py-1 text-xs rounded bg-blue-700 text-white hover:bg-blue-800 disabled:opacity-50"
              >
                {text("Lưu", "Save")}
              </button>
            </div>
          </div>
        ) : (
          <p className="mt-1.5 text-sm text-gray-800 whitespace-pre-wrap break-words">
            {comment.content}
          </p>
        )}

        {replyingToId === comment.id && (
          <div className="mt-3 ml-4 space-y-2 border-l-2 border-blue-200 pl-3">
            <textarea
              rows={2}
              value={replyContent}
              onChange={(e) => setReplyContent(e.target.value)}
              placeholder={text("Nhập nội dung trả lời...", "Write a reply...")}
              className="w-full rounded-md border border-gray-300 px-3 py-1.5 text-sm focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => {
                  setReplyingToId(null);
                  setReplyContent("");
                }}
                className="px-2.5 py-1 text-xs rounded border border-gray-300 text-gray-700 hover:bg-gray-50"
              >
                {text("Hủy", "Cancel")}
              </button>
              <button
                type="button"
                disabled={!replyContent.trim() || createCommentMutation.isPending}
                onClick={() =>
                  createCommentMutation.mutate({
                    content: replyContent.trim(),
                    parentCommentId: comment.id,
                    projectId,
                  })
                }
                className="px-2.5 py-1 text-xs rounded bg-blue-700 text-white hover:bg-blue-800 disabled:opacity-50"
              >
                {text("Gửi trả lời", "Send reply")}
              </button>
            </div>
          </div>
        )}
      </div>
    );
  };

  return (
    <div className="mt-6 pt-5 border-t border-gray-200 space-y-4">
      <div className="flex items-center gap-4 border-b border-gray-200">
        <button
          type="button"
          onClick={() => setActiveTab("comments")}
          className={`pb-2.5 text-sm font-medium border-b-2 transition ${
            activeTab === "comments"
              ? "border-blue-700 text-blue-700"
              : "border-transparent text-gray-500 hover:text-gray-700"
          }`}
        >
          {text("Bình luận", "Comments")} ({comments.length})
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("attachments")}
          className={`pb-2.5 text-sm font-medium border-b-2 transition ${
            activeTab === "attachments"
              ? "border-blue-700 text-blue-700"
              : "border-transparent text-gray-500 hover:text-gray-700"
          }`}
        >
          {text("Tệp đính kèm", "Attachments")} ({attachments.length})
        </button>
        <button
          type="button"
          onClick={() => setActiveTab("activities")}
          className={`pb-2.5 text-sm font-medium border-b-2 transition ${
            activeTab === "activities"
              ? "border-blue-700 text-blue-700"
              : "border-transparent text-gray-500 hover:text-gray-700"
          }`}
        >
          {text("Hoạt động", "Activity")} ({activities.length})
        </button>
      </div>

      {collabError && (
        <div className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-xs text-red-700">
          {collabError}
        </div>
      )}

      {activeTab === "comments" && (
        <div className="space-y-4">
          <div className="space-y-2 relative">
            <textarea
              rows={2}
              value={newComment}
              onChange={(e) => {
                const val = e.target.value;
                setNewComment(val);
                if (val.endsWith("@")) {
                  setShowMentionPicker(true);
                }
              }}
              placeholder={text("Viết bình luận cho công việc này... (nhập @ để nhắc đến thành viên)", "Write a comment... (type @ to mention a member)")}
              className="w-full rounded-md border border-gray-300 px-3 py-2 text-sm focus:border-blue-600 focus:outline-none focus:ring-1 focus:ring-blue-600"
            />
            {showMentionPicker && projectMembers.length > 0 && (
              <div className="rounded-md border border-gray-200 bg-white shadow-md p-1.5 max-h-40 overflow-y-auto">
                <div className="flex items-center justify-between px-2 py-1 text-[11px] font-medium text-gray-500">
                  <span>{text("Chọn thành viên để nhắc đến", "Select a member to mention")}</span>
                  <button
                    type="button"
                    onClick={() => setShowMentionPicker(false)}
                    className="text-gray-400 hover:text-gray-600"
                  >
                    {text("Đóng", "Close")}
                  </button>
                </div>
                {projectMembers
                  .filter((m) => m.userId !== currentUser?.id)
                  .map((member) => {
                    const name = getName(member.userId);
                    return (
                      <button
                        key={member.userId}
                        type="button"
                        onClick={() => {
                          const prefix = newComment.endsWith("@")
                            ? newComment.slice(0, -1)
                            : newComment;
                          const separator =
                            prefix.length > 0 && !prefix.endsWith(" ") ? " " : "";
                          setNewComment(`${prefix}${separator}@${name} `);
                          setMentionedUserIds((prev) =>
                            prev.includes(member.userId)
                              ? prev
                              : [...prev, member.userId]
                          );
                          setShowMentionPicker(false);
                        }}
                        className="w-full text-left px-2.5 py-1.5 text-xs rounded hover:bg-blue-50 text-gray-800 flex items-center justify-between"
                      >
                        <span>{name}</span>
                        <span className="text-[11px] text-gray-400">{member.role}</span>
                      </button>
                    );
                  })}
              </div>
            )}
            <div className="flex items-center justify-between">
              <button
                type="button"
                onClick={() => setShowMentionPicker((prev) => !prev)}
                className="text-xs font-medium text-gray-600 hover:text-blue-700"
              >
                @ {text("Nhắc đến thành viên", "Mention a member")}
              </button>
              <button
                type="button"
                disabled={!newComment.trim() || createCommentMutation.isPending}
                onClick={() =>
                  createCommentMutation.mutate({
                    content: newComment.trim(),
                    mentionedUserIds,
                    projectId,
                  })
                }
                className="rounded-md bg-blue-700 px-3.5 py-1.5 text-sm font-medium text-white hover:bg-blue-800 disabled:opacity-50"
              >
                {createCommentMutation.isPending ? text("Đang gửi...", "Sending...") : text("Gửi bình luận", "Post comment")}
              </button>
            </div>
          </div>

          {isLoadingComments ? (
            <p className="text-xs text-gray-500">{text("Đang tải bình luận...", "Loading comments...")}</p>
          ) : topLevelComments.length === 0 ? (
            <p className="text-xs text-gray-500 italic">
              {text("Chưa có bình luận nào. Hãy bắt đầu trao đổi!", "No comments yet. Start the conversation!")}
            </p>
          ) : (
            <div className="space-y-3">
              {topLevelComments.map((comment) => (
                <div key={comment.id} className="space-y-2">
                  {renderCommentItem(comment, false)}
                  {(repliesByParent[comment.id] || []).map((reply) =>
                    renderCommentItem(reply, true)
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      {activeTab === "attachments" && (
        <div className="space-y-4">
          <div className="flex items-center justify-between gap-2">
            <p className="text-xs text-gray-500">
              {text("Tải lên tệp tài liệu, hình ảnh (tối đa 5 MB).", "Upload documents or images (up to 5 MB).")}
            </p>
            <label className="cursor-pointer rounded-md border border-gray-300 bg-white px-3 py-1.5 text-xs font-medium text-gray-700 hover:bg-gray-50">
              {uploadAttachmentMutation.isPending ? text("Đang tải lên...", "Uploading...") : text("Tải lên tệp", "Upload file")}
              <input
                type="file"
                className="hidden"
                onChange={handleFileSelect}
                disabled={uploadAttachmentMutation.isPending}
              />
            </label>
          </div>

          {isLoadingAttachments ? (
            <p className="text-xs text-gray-500">{text("Đang tải danh sách tệp...", "Loading attachments...")}</p>
          ) : attachments.length === 0 ? (
            <p className="text-xs text-gray-500 italic">
              {text("Chưa có tệp đính kèm nào.", "No attachments yet.")}
            </p>
          ) : (
            <ul className="divide-y divide-gray-200 rounded-md border border-gray-200 bg-white">
              {attachments.map((att) => {
                const canDelete =
                  currentUser?.id === att.uploadedBy || canManageAllTasks;
                return (
                  <li
                    key={att.id}
                    className="flex items-center justify-between gap-3 px-3 py-2.5 text-sm"
                  >
                    <div className="min-w-0">
                      <p className="truncate font-medium text-gray-900">
                        {att.fileName}
                      </p>
                      <p className="text-xs text-gray-500">
                        {formatFileSize(att.fileSize)} • {getName(att.uploadedBy)} •{" "}
                        {formatDateTime(att.createdAt, language)}
                      </p>
                    </div>
                    <div className="flex items-center gap-2 shrink-0 text-xs">
                      <button
                        type="button"
                        onClick={() =>
                          collaborationApi.downloadAttachment(att.id, att.fileName)
                        }
                        className="text-blue-700 hover:underline font-medium"
                      >
                        {text("Tải xuống", "Download")}
                      </button>
                      {canDelete && (
                        <button
                          type="button"
                          onClick={() => deleteAttachmentMutation.mutate(att.id)}
                          disabled={deleteAttachmentMutation.isPending}
                          className="text-red-600 hover:text-red-800 font-medium disabled:opacity-50"
                        >
                          {text("Xóa", "Delete")}
                        </button>
                      )}
                    </div>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      )}

      {activeTab === "activities" && (
        <div className="space-y-3">
          {isLoadingActivities ? (
            <p className="text-xs text-gray-500">{text("Đang tải lịch sử hoạt động...", "Loading activity...")}</p>
          ) : activities.length === 0 ? (
            <p className="text-xs text-gray-500 italic">
              {text("Chưa có hoạt động nào được ghi nhận.", "No activity has been recorded yet.")}
            </p>
          ) : (
            <ul className="space-y-2">
              {activities.map((act) => {
                const badge = ACTION_BADGES[act.actionType] ?? {
                  label: act.actionType,
                  className: "bg-gray-100 text-gray-700 border-gray-200",
                };
                return (
                  <li
                    key={act.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-gray-200 bg-gray-50 px-3 py-2 text-xs"
                  >
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={`inline-flex items-center rounded-full border px-2 py-0.5 font-medium ${badge.className}`}
                      >
                        {text(badge.label, ({ COMMENT_CREATED: "Comment", COMMENT_REPLIED: "Reply", COMMENT_UPDATED: "Edited", COMMENT_DELETED: "Comment deleted", ATTACHMENT_UPLOADED: "File attached", ATTACHMENT_DELETED: "File deleted" } as Record<string, string>)[act.actionType] || act.actionType)}
                      </span>
                      <span className="font-semibold text-gray-900">
                        {getName(act.actorUserId)}
                      </span>
                      <span className="text-gray-700">{act.summary}</span>
                    </div>
                    <span className="text-gray-500">
                      {formatDateTime(act.createdAt, language)}
                    </span>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      )}
    </div>
  );
};
