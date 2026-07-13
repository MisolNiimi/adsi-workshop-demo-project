import { apiClient } from "@/lib/api-client";

export type NotificationType =
  | "LEAVE_REQUESTED"
  | "LEAVE_APPROVED"
  | "LEAVE_REJECTED"
  | "LEAVE_CANCELLED";

export interface NotificationResponse {
  id: string;
  type: NotificationType;
  title: string;
  message: string;
  referenceId: string | null;
  isRead: boolean;
  createdAt: string;
}

export interface UnreadCountResponse {
  count: number;
}

export function fetchNotifications(
  recipientId: string,
  unreadOnly = false,
): Promise<NotificationResponse[]> {
  const params = new URLSearchParams({ recipientId });
  if (unreadOnly) {
    params.set("unreadOnly", "true");
  }
  return apiClient.get<NotificationResponse[]>(`/api/notifications?${params.toString()}`);
}

export function fetchUnreadCount(recipientId: string): Promise<UnreadCountResponse> {
  return apiClient.get<UnreadCountResponse>(
    `/api/notifications/unread-count?recipientId=${recipientId}`,
  );
}

export function markAsRead(
  notificationId: string,
  recipientId: string,
): Promise<NotificationResponse> {
  return apiClient.patch<NotificationResponse>(
    `/api/notifications/${notificationId}/read?recipientId=${recipientId}`,
  );
}

export function markAllAsRead(recipientId: string): Promise<void> {
  return apiClient.patch<void>(
    `/api/notifications/read-all?recipientId=${recipientId}`,
  );
}
