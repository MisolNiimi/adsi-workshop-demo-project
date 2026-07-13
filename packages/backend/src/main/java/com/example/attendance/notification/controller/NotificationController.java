package com.example.attendance.notification.controller;

import com.example.attendance.notification.dto.NotificationResponse;
import com.example.attendance.notification.dto.UnreadCountResponse;
import com.example.attendance.notification.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<NotificationResponse> findByRecipient(
            @RequestParam UUID recipientId,
            @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return notificationService.findByRecipient(recipientId, unreadOnly);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse getUnreadCount(@RequestParam UUID recipientId) {
        return notificationService.getUnreadCount(recipientId);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markAsRead(
            @PathVariable UUID id,
            @RequestParam UUID recipientId) {
        return notificationService.markAsRead(id, recipientId);
    }

    @PatchMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllAsRead(@RequestParam UUID recipientId) {
        notificationService.markAllAsRead(recipientId);
    }
}
