"use client";

import { cn } from "@/lib/utils";
import type { NotificationResponse } from "./notification-api";

interface NotificationItemProps {
  notification: NotificationResponse;
  onRead: (id: string) => void;
}

function formatRelativeTime(dateStr: string): string {
  const now = Date.now();
  const date = new Date(dateStr).getTime();
  const diffMs = now - date;
  const diffMin = Math.floor(diffMs / 60000);

  if (diffMin < 1) return "たった今";
  if (diffMin < 60) return `${diffMin}分前`;
  const diffHour = Math.floor(diffMin / 60);
  if (diffHour < 24) return `${diffHour}時間前`;
  const diffDay = Math.floor(diffHour / 24);
  return `${diffDay}日前`;
}

export function NotificationItem({ notification, onRead }: NotificationItemProps) {
  return (
    <button
      type="button"
      className={cn(
        "w-full text-left px-4 py-3 hover:bg-muted/50 transition-colors border-b last:border-b-0",
        !notification.isRead && "bg-blue-50 dark:bg-blue-950/20",
      )}
      onClick={() => {
        if (!notification.isRead) {
          onRead(notification.id);
        }
      }}
    >
      <div className="flex items-start gap-2">
        {!notification.isRead && (
          <span className="mt-1.5 h-2 w-2 rounded-full bg-blue-500 shrink-0" />
        )}
        <div className="flex-1 min-w-0">
          <p className="text-sm font-medium truncate">{notification.title}</p>
          <p className="text-xs text-muted-foreground mt-0.5 line-clamp-2">
            {notification.message}
          </p>
          <p className="text-xs text-muted-foreground mt-1">
            {formatRelativeTime(notification.createdAt)}
          </p>
        </div>
      </div>
    </button>
  );
}
