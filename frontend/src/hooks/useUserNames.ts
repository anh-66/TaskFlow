import { useQuery } from "@tanstack/react-query";
import { userApi } from "../api/user";
import type { LookupUser } from "../types";

export interface UserNamesMap {
  [userId: string]: string;
}

/**
 * Hook useUserNames:
 * Nhận danh sách user ID, loại bỏ trùng lặp và ID rỗng, gộp một lần
 * gọi POST /users/lookup thông qua TanStack Query và trả về Map id -> displayName.
 */
export const useUserNames = (userIds: (string | undefined | null)[]) => {
  // Lấy danh sách ID duy nhất, hợp lệ và sắp xếp để làm queryKey ổn định
  const uniqueIds = Array.from(
    new Set(userIds.filter((id): id is string => Boolean(id)))
  ).sort();

  const query = useQuery({
    queryKey: ["userNames", uniqueIds],
    queryFn: async (): Promise<UserNamesMap> => {
      if (uniqueIds.length === 0) return {};
      const users: LookupUser[] = await userApi.lookupUsers(uniqueIds);
      const map: UserNamesMap = {};
      users.forEach((u) => {
        map[u.id] = u.displayName;
      });
      return map;
    },
    enabled: uniqueIds.length > 0,
    staleTime: 5 * 60 * 1000, // Cache 5 phút
  });

  const getName = (userId?: string | null): string => {
    if (!userId) return "Chưa xác định";
    if (query.data && query.data[userId]) {
      return query.data[userId];
    }
    return query.isLoading ? "Đang tải..." : userId.substring(0, 8);
  };

  return {
    namesMap: query.data || {},
    getName,
    isLoading: query.isLoading,
  };
};
