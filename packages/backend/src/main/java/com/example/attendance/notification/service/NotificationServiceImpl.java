package com.example.attendance.notification.service;

import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.notification.dto.NotificationResponse;
import com.example.attendance.notification.dto.UnreadCountResponse;
import com.example.attendance.notification.entity.Notification;
import com.example.attendance.notification.entity.NotificationType;
import com.example.attendance.notification.repository.NotificationRepository;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final EmployeeRepository employeeRepository;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            EmployeeRepository employeeRepository) {
        this.notificationRepository = notificationRepository;
        this.employeeRepository = employeeRepository;
    }

    @Override
    @Transactional
    public NotificationResponse create(UUID recipientId, NotificationType type,
                                        String title, String message, UUID referenceId) {
        var recipient = employeeRepository.findById(recipientId)
                .orElseThrow(() -> new IllegalArgumentException("社員が見つかりません: " + recipientId));

        var notification = Notification.builder()
                .id(UuidCreator.getTimeOrderedEpoch())
                .recipient(recipient)
                .type(type)
                .title(title)
                .message(message)
                .referenceId(referenceId)
                .read(false)
                .build();

        return NotificationResponse.from(notificationRepository.save(notification));
    }

    @Override
    public List<NotificationResponse> findByRecipient(UUID recipientId, boolean unreadOnly) {
        List<Notification> notifications;
        if (unreadOnly) {
            notifications = notificationRepository
                    .findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipientId);
        } else {
            notifications = notificationRepository
                    .findByRecipientIdOrderByCreatedAtDesc(recipientId);
        }
        return notifications.stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Override
    public UnreadCountResponse getUnreadCount(UUID recipientId) {
        long count = notificationRepository.countByRecipientIdAndReadFalse(recipientId);
        return new UnreadCountResponse(count);
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(UUID notificationId, UUID recipientId) {
        var notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("通知が見つかりません: " + notificationId));

        if (!notification.getRecipient().getId().equals(recipientId)) {
            throw new IllegalArgumentException("他のユーザーの通知は操作できません");
        }

        notification.setRead(true);
        return NotificationResponse.from(notificationRepository.save(notification));
    }

    @Override
    @Transactional
    public void markAllAsRead(UUID recipientId) {
        notificationRepository.markAllAsRead(recipientId);
    }
}
