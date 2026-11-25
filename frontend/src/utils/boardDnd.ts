import { arrayMove } from "@dnd-kit/sortable";
import type { BoardColumn, BoardResponse, BoardTask } from "../types";

export const COLUMN_DROPPABLE_PREFIX = "column:";

export const getColumnDroppableId = (columnCode: string): string =>
  `${COLUMN_DROPPABLE_PREFIX}${columnCode}`;

export interface MoveTarget {
  task: BoardTask;
  sourceStatus: string;
  targetStatus: string;
  targetIndex: number;
  beforeTaskId: string | null;
  afterTaskId: string | null;
}

/**
 * Kiểm tra người dùng có quyền kéo task trên board hay không:
 * - PM / Org Owner: kéo được mọi task
 * - Member: chỉ kéo được task được giao cho mình
 */
export const canUserDragTask = (
  task: BoardTask,
  currentUserId: string | undefined,
  canManageAllTasks: boolean
): boolean => {
  if (canManageAllTasks) return true;
  if (!currentUserId) return false;
  return task.assigneeIds?.includes(currentUserId) ?? false;
};

const findColumnByTaskId = (
  columns: BoardColumn[],
  taskId: string
): { column: BoardColumn; index: number } | null => {
  for (const col of columns) {
    const idx = col.tasks.findIndex((t) => t.id === taskId);
    if (idx !== -1) {
      return { column: col, index: idx };
    }
  }
  return null;
};

/**
 * Tính toán cột đích, vị trí đích và cặp (beforeTaskId, afterTaskId) khi thả task.
 * Trả về null nếu vị trí không thay đổi hoặc không hợp lệ.
 */
export const calculateMoveTarget = (
  board: BoardResponse,
  activeTaskId: string,
  overId: string
): MoveTarget | null => {
  const columns = board.columns || [];
  const source = findColumnByTaskId(columns, activeTaskId);
  if (!source) return null;

  const activeTask = source.column.tasks[source.index];
  let targetColumn: BoardColumn | undefined;
  let targetIndex: number;

  if (overId.startsWith(COLUMN_DROPPABLE_PREFIX)) {
    const colCode = overId.slice(COLUMN_DROPPABLE_PREFIX.length);
    targetColumn = columns.find((c) => c.code === colCode);
    if (!targetColumn) return null;

    const tasksWithoutActive = targetColumn.tasks.filter(
      (t) => t.id !== activeTaskId
    );
    targetIndex = tasksWithoutActive.length;

    // Kéo thả vào cuối cùng cột cũ mà vốn đã ở cuối -> không đổi vị trí
    if (
      targetColumn.code === source.column.code &&
      source.index === source.column.tasks.length - 1
    ) {
      return null;
    }

    const beforeTaskId =
      targetIndex > 0 ? tasksWithoutActive[targetIndex - 1].id : null;

    return {
      task: activeTask,
      sourceStatus: source.column.code,
      targetStatus: targetColumn.code,
      targetIndex,
      beforeTaskId,
      afterTaskId: null,
    };
  }

  // Thả lên một task cụ thể
  const overLoc = findColumnByTaskId(columns, overId);
  if (!overLoc) return null;
  targetColumn = overLoc.column;

  if (targetColumn.code === source.column.code) {
    if (source.index === overLoc.index) {
      return null;
    }
    const reordered = arrayMove(
      targetColumn.tasks,
      source.index,
      overLoc.index
    );
    targetIndex = overLoc.index;
    const beforeTaskId =
      targetIndex > 0 ? reordered[targetIndex - 1].id : null;
    const afterTaskId =
      targetIndex < reordered.length - 1 ? reordered[targetIndex + 1].id : null;

    return {
      task: activeTask,
      sourceStatus: source.column.code,
      targetStatus: targetColumn.code,
      targetIndex,
      beforeTaskId,
      afterTaskId,
    };
  }

  // Kéo sang cột khác, thả lên task `overId`
  const tasksWithoutActive = targetColumn.tasks.filter(
    (t) => t.id !== activeTaskId
  );
  targetIndex = overLoc.index;
  const beforeTaskId =
    targetIndex > 0 ? tasksWithoutActive[targetIndex - 1].id : null;
  const afterTaskId =
    targetIndex < tasksWithoutActive.length
      ? tasksWithoutActive[targetIndex].id
      : null;

  return {
    task: activeTask,
    sourceStatus: source.column.code,
    targetStatus: targetColumn.code,
    targetIndex,
    beforeTaskId,
    afterTaskId,
  };
};

/**
 * Tạo bản sao BoardResponse mới cho cập nhật lạc quan (optimistic update).
 */
export const applyOptimisticMove = (
  board: BoardResponse,
  activeTaskId: string,
  targetStatus: string,
  targetIndex: number
): BoardResponse => {
  const source = findColumnByTaskId(board.columns, activeTaskId);
  if (!source) return board;

  const movingTask = source.column.tasks[source.index];

  return {
    ...board,
    columns: board.columns.map((col) => {
      const filtered = col.tasks.filter((t) => t.id !== activeTaskId);
      if (col.code !== targetStatus) {
        return { ...col, tasks: filtered };
      }
      const clampedIndex = Math.max(0, Math.min(targetIndex, filtered.length));
      const nextTasks = [
        ...filtered.slice(0, clampedIndex),
        movingTask,
        ...filtered.slice(clampedIndex),
      ];
      return { ...col, tasks: nextTasks };
    }),
  };
};
