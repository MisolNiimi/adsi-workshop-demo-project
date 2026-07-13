package com.example.attendance.report.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DailyDetailRecord(
    UUID employeeId,
    String employeeName,
    String departmentName,
    LocalDate workDate,
    Instant clockIn,
    Instant clockOut,
    String clockInMemo,
    String clockOutMemo,
    int workMinutes,
    int overtimeMinutes
) {}
