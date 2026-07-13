"use client";

import { Button } from "@/components/ui/button";
import { useMarkAllAsRead, useMarkAsRead, useNotifications } from "./useNotifications";
import { NotificationItem } from "./NotificationItem";

export function NotificationDropdown() {
  const { data: notifications = [] } = useNotifications();
  const markAsReadMutation = useMarkAsRead();
  const markAllAsReadMutation = useMarkAllAsRead();

  return (
    <div className="w-80 max-h-96 overflow-y-auto">
      {notifications.length === 0 ? (
        <p className="p-4 text-sm text-muted-foreground text-center">
          通知はありません
        </p>
      ) : (
        <>
          <div className="max-h-80 overflow-y-auto">
            {notifications.slice(0, 20).map((notification) => (
              <NotificationItem
                key={notification.id}
                notification={notification}
                onRead={(id) => markAsReadMutation.mutate(id)}
              />
            ))}
          </div>
          {notifications.some((n) => !n.isRead) && (
            <div className="p-2 border-t">
              <Button
                variant="ghost"
                size="sm"
                className="w-full text-xs"
                onClick={() => markAllAsReadMutation.mutate()}
                disabled={markAllAsReadMutation.isPending}
              >
                すべて既読にする
              </Button>
            </div>
          )}
        </>
      )}
    </div>
  );
}
