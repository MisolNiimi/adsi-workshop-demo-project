package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record LeaveResponse(
        UUID id,
        LeaveType leaveType,
        String leaveTypeName,
        LocalDate startDate,
        LocalDate endDate,
        List<LeaveRequestDayDto> days,
        String reason,
        LeaveStatus status,
        String requesterName,
        String approverName,
        String rejectReason,
        double totalDays,
        Long version,
        Instant createdAt
) {
    public static LeaveResponse from(LeaveRequest lr) {
        List<LeaveRequestDayDto> dayDtos = lr.getDays().stream()
                .map(d -> new LeaveRequestDayDto(d.getLeaveDate(), d.getLeaveUnit()))
                .toList();

        return new LeaveResponse(
                lr.getId(),
                lr.getLeaveType(),
                lr.getLeaveType().displayName(),
                lr.getStartDate(),
                lr.getEndDate(),
                dayDtos,
                lr.getReason(),
                lr.getStatus(),
                lr.getRequester().getName(),
                lr.getApprover() != null ? lr.getApprover().getName() : null,
                lr.getRejectReason(),
                lr.totalDays(),
                lr.getVersion(),
                lr.getCreatedAt()
        );
    }
}
