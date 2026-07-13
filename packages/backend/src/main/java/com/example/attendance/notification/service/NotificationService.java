package com.example.attendance.notification.service;

import com.example.attendance.notification.dto.NotificationResponse;
import com.example.attendance.notification.dto.UnreadCountResponse;
import com.example.attendance.notification.entity.NotificationType;

import java.util.List;
import java.util.UUID;

public interface NotificationService {

    NotificationResponse create(UUID recipientId, NotificationType type, String title, String message, UUID referenceId);

    List<NotificationResponse> findByRecipient(UUID recipientId, boolean unreadOnly);

    UnreadCountResponse getUnreadCount(UUID recipientId);

    NotificationResponse markAsRead(UUID notificationId, UUID recipientId);

    void markAllAsRead(UUID recipientId);
}
