package com.example.attendance.report.service;

import com.example.attendance.report.dto.DailyDetailRecord;
import com.example.attendance.report.dto.EmployeeMonthlyRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@Service
public class CsvExportServiceImpl implements CsvExportService {

    private static final byte[] UTF8_BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
    private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @Override
    public byte[] exportToCsv(String month, List<EmployeeMonthlyRecord> records) {
        var baos = new ByteArrayOutputStream();
        baos.writeBytes(UTF8_BOM);

        var writer = new PrintWriter(new OutputStreamWriter(baos, StandardCharsets.UTF_8));
        writer.println("社員名,部署,出勤日数,勤務時間（分）,残業時間（分）,欠勤日数");

        for (var record : records) {
            writer.printf("%s,%s,%d,%d,%d,%d%n",
                    escapeCsv(record.employeeName()),
                    escapeCsv(record.departmentName()),
                    record.workDays(),
                    record.totalWorkMinutes(),
                    record.totalOvertimeMinutes(),
                    record.absentDays());
        }

        writer.flush();
        log.info("CSV exported: month={}, records={}", month, records.size());
        return baos.toByteArray();
    }

    @Override
    public byte[] exportDailyDetailToCsv(String month, List<DailyDetailRecord> records) {
        var baos = new ByteArrayOutputStream();
        baos.writeBytes(UTF8_BOM);

        var writer = new PrintWriter(new OutputStreamWriter(baos, StandardCharsets.UTF_8));
        writer.println("日付,社員名,部署,出勤時刻,退勤時刻,勤務時間（分）,残業時間（分）,出勤メモ,退勤メモ");

        for (var record : records) {
            writer.printf("%s,%s,%s,%s,%s,%d,%d,%s,%s%n",
                    record.workDate(),
                    escapeCsv(record.employeeName()),
                    escapeCsv(record.departmentName()),
                    formatTime(record.clockIn()),
                    formatTime(record.clockOut()),
                    record.workMinutes(),
                    record.overtimeMinutes(),
                    escapeCsv(record.clockInMemo()),
                    escapeCsv(record.clockOutMemo()));
        }

        writer.flush();
        log.info("Daily detail CSV exported: month={}, records={}", month, records.size());
        return baos.toByteArray();
    }

    private String formatTime(Instant instant) {
        if (instant == null) {
            return "";
        }
        return instant.atZone(JST).format(TIME_FMT);
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        var sanitized = sanitizeFormulaInjection(value);
        if (sanitized.contains(",") || sanitized.contains("\"") || sanitized.contains("\n")) {
            return "\"" + sanitized.replace("\"", "\"\"") + "\"";
        }
        return sanitized;
    }

    private String sanitizeFormulaInjection(String value) {
        if (value.isEmpty()) {
            return value;
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@'
                || first == '\t' || first == '|' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}
