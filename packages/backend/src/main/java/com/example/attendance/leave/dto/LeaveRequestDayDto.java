package com.example.attendance.leave.dto;

import com.example.attendance.leave.entity.LeaveUnit;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record LeaveRequestDayDto(
        @NotNull LocalDate date,
        @NotNull LeaveUnit unit
) {
}
