package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record PendingLeaveResponse(
        UUID id,
        UUID requesterId,
        String requesterName,
        LeaveType leaveType,
        String leaveTypeName,
        LocalDate startDate,
        LocalDate endDate,
        List<LeaveRequestDayDto> days,
        String reason,
        double totalDays,
        Long version,
        Instant createdAt
) {
    public static PendingLeaveResponse from(LeaveRequest lr) {
        List<LeaveRequestDayDto> dayDtos = lr.getDays().stream()
                .map(d -> new LeaveRequestDayDto(d.getLeaveDate(), d.getLeaveUnit()))
                .toList();

        return new PendingLeaveResponse(
                lr.getId(),
                lr.getRequester().getId(),
                lr.getRequester().getName(),
                lr.getLeaveType(),
                lr.getLeaveType().displayName(),
                lr.getStartDate(),
                lr.getEndDate(),
                dayDtos,
                lr.getReason(),
                lr.totalDays(),
                lr.getVersion(),
                lr.getCreatedAt()
        );
    }
}
