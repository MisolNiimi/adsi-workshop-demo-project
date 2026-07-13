package com.example.attendance.leave.controller;

import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveRequestDayDto;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.entity.LeaveUnit;
import com.example.attendance.leave.service.LeaveService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeaveController.class)
@AutoConfigureMockMvc(addFilters = false)
class LeaveControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LeaveService leaveService;

    private final UUID userId = UUID.randomUUID();
    private final UUID leaveId = UUID.randomUUID();

    @Test
    @DisplayName("POST /api/leaves — 201 で休暇申請作成")
    void create_returns201() throws Exception {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        var request = new LeaveCreateRequest(
                LeaveType.ANNUAL_PAID, tomorrow, tomorrow,
                List.of(new LeaveRequestDayDto(tomorrow, LeaveUnit.FULL_DAY)),
                "私用");

        var response = buildResponse(LeaveStatus.PENDING);
        when(leaveService.create(eq(userId), any())).thenReturn(response);

        mockMvc.perform(post("/api/leaves")
                        .param("requesterId", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    @DisplayName("GET /api/leaves — 200 で一覧取得")
    void findByRequester_returns200() throws Exception {
        when(leaveService.findByRequester(userId, null))
                .thenReturn(List.of(buildResponse(LeaveStatus.PENDING)));

        mockMvc.perform(get("/api/leaves")
                        .param("requesterId", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].leaveType").value("ANNUAL_PAID"));
    }

    @Test
    @DisplayName("GET /api/leaves/pending — 200 で承認待ち一覧")
    void findPending_returns200() throws Exception {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        var pending = new PendingLeaveResponse(
                leaveId, userId, "田中太郎", LeaveType.ANNUAL_PAID, "年次有給休暇",
                tomorrow, tomorrow,
                List.of(new LeaveRequestDayDto(tomorrow, LeaveUnit.FULL_DAY)),
                null, 1.0, 0L, Instant.now());
        when(leaveService.findPending(userId)).thenReturn(List.of(pending));

        mockMvc.perform(get("/api/leaves/pending")
                        .param("managerId", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requesterName").value("田中太郎"));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/approve — 200 で承認")
    void approve_returns200() throws Exception {
        var response = buildResponse(LeaveStatus.APPROVED);
        when(leaveService.approve(eq(leaveId), eq(userId), eq(0L))).thenReturn(response);

        mockMvc.perform(patch("/api/leaves/{id}/approve", leaveId)
                        .param("approverId", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/reject — 200 で却下")
    void reject_returns200() throws Exception {
        var response = buildResponse(LeaveStatus.REJECTED);
        when(leaveService.reject(eq(leaveId), eq(userId), eq("繁忙期"), eq(0L)))
                .thenReturn(response);

        mockMvc.perform(patch("/api/leaves/{id}/reject", leaveId)
                        .param("approverId", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"繁忙期\",\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    @Test
    @DisplayName("PATCH /api/leaves/{id}/cancel — 200 で取消")
    void cancel_returns200() throws Exception {
        var response = buildResponse(LeaveStatus.CANCELLED);
        when(leaveService.cancel(eq(leaveId), eq(userId), eq(1L))).thenReturn(response);

        mockMvc.perform(patch("/api/leaves/{id}/cancel", leaveId)
                        .param("requesterId", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    private LeaveResponse buildResponse(LeaveStatus status) {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        return new LeaveResponse(
                leaveId, LeaveType.ANNUAL_PAID, "年次有給休暇",
                tomorrow, tomorrow,
                List.of(new LeaveRequestDayDto(tomorrow, LeaveUnit.FULL_DAY)),
                "私用", status, "田中太郎", null, null,
                1.0, 0L, Instant.now());
    }
}
