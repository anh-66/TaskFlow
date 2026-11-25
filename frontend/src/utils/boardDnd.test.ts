import { describe, it, expect } from "vitest";
import {
  applyOptimisticMove,
  calculateMoveTarget,
  canUserDragTask,
  getColumnDroppableId,
} from "./boardDnd";
import type { BoardResponse, BoardTask } from "../types";

const makeTask = (id: string, assigneeIds: string[] = [], version = 1): BoardTask => ({
  id,
  title: `Task ${id}`,
  priority: "MEDIUM",
  dueDate: null,
  assigneeIds,
  version,
});

const makeBoard = (): BoardResponse => ({
  columns: [
    {
      code: "TODO",
      name: "Cần làm",
      position: 0,
      isDone: false,
      truncated: false,
      tasks: [makeTask("t1", ["u1"]), makeTask("t2", ["u2"]), makeTask("t3", [])],
    },
    {
      code: "IN_PROGRESS",
      name: "Đang thực hiện",
      position: 1,
      isDone: false,
      truncated: false,
      tasks: [makeTask("t4", ["u1"]), makeTask("t5", ["u2"])],
    },
    {
      code: "REVIEW",
      name: "Đang duyệt",
      position: 2,
      isDone: false,
      truncated: false,
      tasks: [],
    },
    {
      code: "DONE",
      name: "Hoàn thành",
      position: 3,
      isDone: true,
      truncated: false,
      tasks: [],
    },
  ],
});

describe("boardDnd helpers", () => {
  describe("canUserDragTask", () => {
    it("cho phép PM/Owner kéo mọi task", () => {
      expect(canUserDragTask(makeTask("t1", []), "u1", true)).toBe(true);
      expect(canUserDragTask(makeTask("t2", ["u2"]), "u1", true)).toBe(true);
    });

    it("chỉ cho phép Member kéo task được giao cho mình", () => {
      expect(canUserDragTask(makeTask("t1", ["u1"]), "u1", false)).toBe(true);
      expect(canUserDragTask(makeTask("t2", ["u2"]), "u1", false)).toBe(false);
      expect(canUserDragTask(makeTask("t3", []), "u1", false)).toBe(false);
    });
  });

  describe("calculateMoveTarget", () => {
    it("tính đúng before/after khi kéo xuống cuối trong cùng cột", () => {
      const board = makeBoard();
      // Kéo t1 (index 0) xuống thả lên t3 (index 2) -> [t2, t3, t1]
      const target = calculateMoveTarget(board, "t1", "t3");
      expect(target).toMatchObject({
        targetStatus: "TODO",
        targetIndex: 2,
        beforeTaskId: "t3",
        afterTaskId: null,
      });
    });

    it("tính đúng before/after khi kéo lên đầu trong cùng cột", () => {
      const board = makeBoard();
      // Kéo t3 (index 2) lên thả lên t1 (index 0) -> [t3, t1, t2]
      const target = calculateMoveTarget(board, "t3", "t1");
      expect(target).toMatchObject({
        targetStatus: "TODO",
        targetIndex: 0,
        beforeTaskId: null,
        afterTaskId: "t1",
      });
    });

    it("tính đúng before/after khi kéo vào giữa trong cùng cột", () => {
      const board = makeBoard();
      // Kéo t1 (index 0) thả lên t2 (index 1) -> [t2, t1, t3]
      const target = calculateMoveTarget(board, "t1", "t2");
      expect(target).toMatchObject({
        targetStatus: "TODO",
        targetIndex: 1,
        beforeTaskId: "t2",
        afterTaskId: "t3",
      });
    });

    it("tính đúng before/after khi kéo sang cột khác thả lên một task", () => {
      const board = makeBoard();
      // Kéo t1 sang cột IN_PROGRESS thả lên t5 (index 1) -> [t4, t1, t5]
      const target = calculateMoveTarget(board, "t1", "t5");
      expect(target).toMatchObject({
        targetStatus: "IN_PROGRESS",
        targetIndex: 1,
        beforeTaskId: "t4",
        afterTaskId: "t5",
      });
    });

    it("tính đúng before/after khi kéo sang cột trống", () => {
      const board = makeBoard();
      const target = calculateMoveTarget(
        board,
        "t1",
        getColumnDroppableId("REVIEW")
      );
      expect(target).toMatchObject({
        targetStatus: "REVIEW",
        targetIndex: 0,
        beforeTaskId: null,
        afterTaskId: null,
      });
    });

    it("tính đúng before/after khi kéo sang cuối cột khác có sẵn task", () => {
      const board = makeBoard();
      const target = calculateMoveTarget(
        board,
        "t1",
        getColumnDroppableId("IN_PROGRESS")
      );
      expect(target).toMatchObject({
        targetStatus: "IN_PROGRESS",
        targetIndex: 2,
        beforeTaskId: "t5",
        afterTaskId: null,
      });
    });

    it("trả về null nếu thả đúng vị trí hiện tại", () => {
      const board = makeBoard();
      expect(calculateMoveTarget(board, "t1", "t1")).toBeNull();
      expect(
        calculateMoveTarget(board, "t3", getColumnDroppableId("TODO"))
      ).toBeNull();
    });
  });

  describe("applyOptimisticMove", () => {
    it("di chuyển task sang cột đích đúng vị trí mà không mutate board gốc", () => {
      const board = makeBoard();
      const updated = applyOptimisticMove(board, "t1", "IN_PROGRESS", 1);

      expect(board.columns[0].tasks.map((t) => t.id)).toEqual(["t1", "t2", "t3"]);
      expect(updated.columns[0].tasks.map((t) => t.id)).toEqual(["t2", "t3"]);
      expect(updated.columns[1].tasks.map((t) => t.id)).toEqual([
        "t4",
        "t1",
        "t5",
      ]);
    });
  });
});
