package com.example.attendance.notification.controller;

import com.example.attendance.notification.dto.NotificationResponse;
import com.example.attendance.notification.dto.UnreadCountResponse;
import com.example.attendance.notification.entity.NotificationType;
import com.example.attendance.notification.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@AutoConfigureMockMvc(addFilters = false)
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    private final UUID userId = UUID.randomUUID();
    private final UUID notificationId = UUID.randomUUID();

    @Test
    @DisplayName("GET /api/notifications — 200 で通知一覧が返る")
    void findByRecipient_returns200() throws Exception {
        var response = new NotificationResponse(
                notificationId, NotificationType.LEAVE_REQUESTED,
                "休暇申請あり", "テストメッセージ", UUID.randomUUID(),
                false, Instant.now());
        when(notificationService.findByRecipient(userId, false))
                .thenReturn(List.of(response));

        mockMvc.perform(get("/api/notifications")
                        .param("recipientId", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("休暇申請あり"))
                .andExpect(jsonPath("$[0].isRead").value(false));
    }

    @Test
    @DisplayName("GET /api/notifications/unread-count — 200 で未読件数が返る")
    void getUnreadCount_returns200() throws Exception {
        when(notificationService.getUnreadCount(userId))
                .thenReturn(new UnreadCountResponse(5));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .param("recipientId", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(5));
    }

    @Test
    @DisplayName("PATCH /api/notifications/{id}/read — 200 で既読になる")
    void markAsRead_returns200() throws Exception {
        var response = new NotificationResponse(
                notificationId, NotificationType.LEAVE_APPROVED,
                "承認されました", "テスト", null, true, Instant.now());
        when(notificationService.markAsRead(notificationId, userId))
                .thenReturn(response);

        mockMvc.perform(patch("/api/notifications/{id}/read", notificationId)
                        .param("recipientId", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));
    }

    @Test
    @DisplayName("PATCH /api/notifications/read-all — 204 で全て既読")
    void markAllAsRead_returns204() throws Exception {
        mockMvc.perform(patch("/api/notifications/read-all")
                        .param("recipientId", userId.toString()))
                .andExpect(status().isNoContent());

        verify(notificationService).markAllAsRead(userId);
    }
}
