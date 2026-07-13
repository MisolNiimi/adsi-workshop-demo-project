package com.example.attendance.report.service;

import com.example.attendance.report.dto.DailyDetailRecord;
import com.example.attendance.report.dto.MonthlyReportResponse;

import java.util.List;
import java.util.UUID;

public interface ReportService {

    MonthlyReportResponse getMonthlyReport(String month, UUID departmentId);

    List<DailyDetailRecord> getDailyDetailRecords(String month, UUID departmentId);
}
