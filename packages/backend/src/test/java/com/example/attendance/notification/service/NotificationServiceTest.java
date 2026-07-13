package com.example.attendance.notification.service;

import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.notification.dto.NotificationResponse;
import com.example.attendance.notification.entity.Notification;
import com.example.attendance.notification.entity.NotificationType;
import com.example.attendance.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    private NotificationServiceImpl service;

    private final UUID recipientId = UUID.randomUUID();
    private final UUID otherUserId = UUID.randomUUID();
    private Employee recipient;

    @BeforeEach
    void setUp() {
        service = new NotificationServiceImpl(notificationRepository, employeeRepository);
        recipient = Employee.builder().id(recipientId).name("田中太郎").build();
    }

    @Test
    @DisplayName("通知作成: エンティティが保存される")
    void create_savesNotification() {
        when(employeeRepository.findById(recipientId)).thenReturn(Optional.of(recipient));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UUID refId = UUID.randomUUID();
        NotificationResponse result = service.create(
                recipientId, NotificationType.LEAVE_REQUESTED,
                "休暇申請あり", "田中太郎さんが休暇を申請しました", refId);

        assertThat(result.type()).isEqualTo(NotificationType.LEAVE_REQUESTED);
        assertThat(result.title()).isEqualTo("休暇申請あり");
        assertThat(result.referenceId()).isEqualTo(refId);
        assertThat(result.isRead()).isFalse();

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isNotNull();
    }

    @Test
    @DisplayName("通知一覧取得: 指定ユーザーの通知のみ返る")
    void findByRecipient_returnsOnlyOwnNotifications() {
        var n1 = buildNotification(recipientId, "通知1", false);
        var n2 = buildNotification(recipientId, "通知2", true);
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId))
                .thenReturn(List.of(n1, n2));

        List<NotificationResponse> result = service.findByRecipient(recipientId, false);

        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("通知一覧取得: 未読のみフィルタ")
    void findByRecipient_unreadOnly() {
        var n1 = buildNotification(recipientId, "未読", false);
        when(notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipientId))
                .thenReturn(List.of(n1));

        List<NotificationResponse> result = service.findByRecipient(recipientId, true);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).isRead()).isFalse();
    }

    @Test
    @DisplayName("未読件数取得: 未読のみカウント")
    void getUnreadCount_countsUnreadOnly() {
        when(notificationRepository.countByRecipientIdAndReadFalse(recipientId)).thenReturn(3L);

        var result = service.getUnreadCount(recipientId);

        assertThat(result.count()).isEqualTo(3);
    }

    @Test
    @DisplayName("既読にする: isRead が true に変わる")
    void markAsRead_setsReadTrue() {
        var notification = buildNotification(recipientId, "通知", false);
        when(notificationRepository.findById(notification.getId()))
                .thenReturn(Optional.of(notification));
        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponse result = service.markAsRead(notification.getId(), recipientId);

        assertThat(result.isRead()).isTrue();
    }

    @Test
    @DisplayName("既読にする: 他人の通知は操作不可")
    void markAsRead_otherUser_throwsException() {
        var notification = buildNotification(recipientId, "通知", false);
        when(notificationRepository.findById(notification.getId()))
                .thenReturn(Optional.of(notification));

        assertThatThrownBy(() -> service.markAsRead(notification.getId(), otherUserId))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("全て既読: 対象ユーザーの未読が全て既読に")
    void markAllAsRead_updatesAllUnread() {
        service.markAllAsRead(recipientId);

        verify(notificationRepository).markAllAsRead(recipientId);
    }

    private Notification buildNotification(UUID recipientId, String title, boolean read) {
        var emp = Employee.builder().id(recipientId).build();
        return Notification.builder()
                .id(UUID.randomUUID())
                .recipient(emp)
                .type(NotificationType.LEAVE_REQUESTED)
                .title(title)
                .message("テストメッセージ")
                .referenceId(UUID.randomUUID())
                .read(read)
                .createdAt(Instant.now())
                .build();
    }
}
