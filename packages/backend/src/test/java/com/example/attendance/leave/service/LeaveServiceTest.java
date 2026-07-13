package com.example.attendance.leave.service;

import com.example.attendance.attendance.entity.AttendanceRecord;
import com.example.attendance.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.department.entity.Department;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveRequestDayDto;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestDay;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveType;
import com.example.attendance.leave.entity.LeaveUnit;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import com.example.attendance.notification.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private AttendanceRecordRepository attendanceRecordRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private NotificationService notificationService;

    private LeaveServiceImpl service;

    private Department department;
    private Employee requester;
    private Employee manager;
    private final UUID requesterId = UUID.randomUUID();
    private final UUID managerId = UUID.randomUUID();
    private final UUID departmentId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new LeaveServiceImpl(
                leaveRequestRepository, attendanceRecordRepository,
                employeeRepository, notificationService);

        department = Department.builder().id(departmentId).name("開発部").build();
        requester = Employee.builder()
                .id(requesterId).name("田中太郎").department(department).isManager(false).build();
        manager = Employee.builder()
                .id(managerId).name("鈴木部長").department(department).isManager(true).build();
    }

    @Test
    @DisplayName("休暇申請作成: 正常（単日・全日）")
    void create_singleFullDay_success() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        var request = new LeaveCreateRequest(
                LeaveType.ANNUAL_PAID, tomorrow, tomorrow,
                List.of(new LeaveRequestDayDto(tomorrow, LeaveUnit.FULL_DAY)),
                "私用のため");

        when(employeeRepository.findById(requesterId)).thenReturn(Optional.of(requester));
        when(leaveRequestRepository.existsOverlapping(eq(requesterId), eq(tomorrow), any()))
                .thenReturn(false);
        when(leaveRequestRepository.save(any(LeaveRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(employeeRepository.findByDepartmentIdAndIsManagerTrue(departmentId))
                .thenReturn(Optional.of(manager));

        LeaveResponse result = service.create(requesterId, request);

        assertThat(result.status()).isEqualTo(LeaveStatus.PENDING);
        assertThat(result.leaveType()).isEqualTo(LeaveType.ANNUAL_PAID);
        assertThat(result.totalDays()).isEqualTo(1.0);
        verify(notificationService).create(eq(managerId), any(), any(), any(), any());
    }

    @Test
    @DisplayName("休暇申請作成: 正常（期間・半日混合）")
    void create_multiDayWithHalfDay_success() {
        LocalDate start = LocalDate.now().plusDays(1);
        LocalDate end = start.plusDays(2);
        var days = List.of(
                new LeaveRequestDayDto(start, LeaveUnit.FULL_DAY),
                new LeaveRequestDayDto(start.plusDays(1), LeaveUnit.FULL_DAY),
                new LeaveRequestDayDto(end, LeaveUnit.AM_HALF));
        var request = new LeaveCreateRequest(LeaveType.ANNUAL_PAID, start, end, days, null);

        when(employeeRepository.findById(requesterId)).thenReturn(Optional.of(requester));
        when(leaveRequestRepository.existsOverlapping(eq(requesterId), any(), any()))
                .thenReturn(false);
        when(leaveRequestRepository.save(any(LeaveRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(employeeRepository.findByDepartmentIdAndIsManagerTrue(departmentId))
                .thenReturn(Optional.of(manager));

        LeaveResponse result = service.create(requesterId, request);

        assertThat(result.totalDays()).isEqualTo(2.5);
    }

    @Test
    @DisplayName("休暇申請作成: 過去日付エラー")
    void create_pastDate_throwsException() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        var request = new LeaveCreateRequest(
                LeaveType.ANNUAL_PAID, yesterday, yesterday,
                List.of(new LeaveRequestDayDto(yesterday, LeaveUnit.FULL_DAY)),
                null);

        when(employeeRepository.findById(requesterId)).thenReturn(Optional.of(requester));

        assertThatThrownBy(() -> service.create(requesterId, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("過去");
    }

    @Test
    @DisplayName("休暇申請作成: 重複申請エラー")
    void create_overlapping_throwsException() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        var request = new LeaveCreateRequest(
                LeaveType.ANNUAL_PAID, tomorrow, tomorrow,
                List.of(new LeaveRequestDayDto(tomorrow, LeaveUnit.FULL_DAY)),
                null);

        when(employeeRepository.findById(requesterId)).thenReturn(Optional.of(requester));
        when(leaveRequestRepository.existsOverlapping(eq(requesterId), eq(tomorrow), any()))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(requesterId, request))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("重複");
    }

    @Test
    @DisplayName("承認: 正常（勤怠データ反映確認）")
    void approve_success_createsAttendanceRecords() {
        var leaveRequest = buildPendingLeaveRequest();
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LeaveResponse result = service.approve(leaveRequest.getId(), managerId, 0L);

        assertThat(result.status()).isEqualTo(LeaveStatus.APPROVED);
        ArgumentCaptor<AttendanceRecord> captor = ArgumentCaptor.forClass(AttendanceRecord.class);
        verify(attendanceRecordRepository).save(captor.capture());
        AttendanceRecord saved = captor.getValue();
        assertThat(saved.getLeaveType()).isEqualTo(LeaveType.ANNUAL_PAID);
        assertThat(saved.getLeaveUnit()).isEqualTo(LeaveUnit.FULL_DAY);
        assertThat(saved.getClockIn()).isNull();
    }

    @Test
    @DisplayName("承認: 他部署エラー")
    void approve_differentDepartment_throwsException() {
        var otherDept = Department.builder().id(UUID.randomUUID()).name("営業部").build();
        var otherManager = Employee.builder()
                .id(UUID.randomUUID()).name("他部署上長").department(otherDept).isManager(true).build();

        var leaveRequest = buildPendingLeaveRequest();
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(otherManager.getId()))
                .thenReturn(Optional.of(otherManager));

        assertThatThrownBy(() -> service.approve(leaveRequest.getId(), otherManager.getId(), 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("部署");
    }

    @Test
    @DisplayName("承認: 上長自己承認")
    void approve_selfApproval_success() {
        var managerLeave = buildLeaveRequest(manager, LeaveStatus.PENDING);
        when(leaveRequestRepository.findById(managerLeave.getId()))
                .thenReturn(Optional.of(managerLeave));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LeaveResponse result = service.approve(managerLeave.getId(), managerId, 0L);

        assertThat(result.status()).isEqualTo(LeaveStatus.APPROVED);
    }

    @Test
    @DisplayName("承認: 楽観ロックエラー")
    void approve_versionMismatch_throwsException() {
        var leaveRequest = buildPendingLeaveRequest();
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));

        assertThatThrownBy(() -> service.approve(leaveRequest.getId(), managerId, 99L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("更新");
    }

    @Test
    @DisplayName("却下: 正常")
    void reject_success() {
        var leaveRequest = buildPendingLeaveRequest();
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));
        when(employeeRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        LeaveResponse result = service.reject(leaveRequest.getId(), managerId, "繁忙期のため", 0L);

        assertThat(result.status()).isEqualTo(LeaveStatus.REJECTED);
        assertThat(result.rejectReason()).isEqualTo("繁忙期のため");
    }

    @Test
    @DisplayName("取消: APPROVED から CANCELLED")
    void cancel_fromApproved_success() {
        var leaveRequest = buildLeaveRequest(requester, LeaveStatus.APPROVED);
        leaveRequest.setVersion(1L);
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));
        when(leaveRequestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(attendanceRecordRepository.findByEmployeeIdAndWorkDateAndLeaveTypeIsNotNull(
                any(), any())).thenReturn(Optional.of(
                AttendanceRecord.builder().id(UUID.randomUUID()).leaveType(LeaveType.ANNUAL_PAID).build()));

        LeaveResponse result = service.cancel(leaveRequest.getId(), requesterId, 1L);

        assertThat(result.status()).isEqualTo(LeaveStatus.CANCELLED);
        verify(attendanceRecordRepository).delete(any(AttendanceRecord.class));
    }

    @Test
    @DisplayName("取消: PENDING からは不可")
    void cancel_fromPending_throwsException() {
        var leaveRequest = buildPendingLeaveRequest();
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));

        assertThatThrownBy(() -> service.cancel(leaveRequest.getId(), requesterId, 0L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("承認済み");
    }

    @Test
    @DisplayName("取消: 他人の申請は取消不可")
    void cancel_byOtherUser_throwsException() {
        var leaveRequest = buildLeaveRequest(requester, LeaveStatus.APPROVED);
        leaveRequest.setVersion(1L);
        when(leaveRequestRepository.findById(leaveRequest.getId()))
                .thenReturn(Optional.of(leaveRequest));

        UUID otherUserId = UUID.randomUUID();
        var otherDept = Department.builder().id(UUID.randomUUID()).name("営業部").build();
        var otherUser = Employee.builder()
                .id(otherUserId).name("他部署社員").department(otherDept).isManager(false).build();
        when(employeeRepository.findById(otherUserId)).thenReturn(Optional.of(otherUser));

        assertThatThrownBy(() -> service.cancel(leaveRequest.getId(), otherUserId, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("申請者本人");
    }

    @Test
    @DisplayName("一覧取得: ステータスフィルタ")
    void findByRequester_withStatusFilter() {
        var lr = buildLeaveRequest(requester, LeaveStatus.APPROVED);
        when(leaveRequestRepository.findByRequesterIdAndStatusOrderByCreatedAtDesc(
                requesterId, LeaveStatus.APPROVED))
                .thenReturn(List.of(lr));

        List<LeaveResponse> result = service.findByRequester(requesterId, LeaveStatus.APPROVED);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(LeaveStatus.APPROVED);
    }

    private LeaveRequest buildPendingLeaveRequest() {
        return buildLeaveRequest(requester, LeaveStatus.PENDING);
    }

    private LeaveRequest buildLeaveRequest(Employee emp, LeaveStatus status) {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        var lr = LeaveRequest.builder()
                .id(UUID.randomUUID())
                .requester(emp)
                .leaveType(LeaveType.ANNUAL_PAID)
                .startDate(tomorrow)
                .endDate(tomorrow)
                .status(status)
                .version(0L)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .days(new java.util.ArrayList<>())
                .build();
        var day = LeaveRequestDay.builder()
                .id(UUID.randomUUID())
                .leaveRequest(lr)
                .leaveDate(tomorrow)
                .leaveUnit(LeaveUnit.FULL_DAY)
                .build();
        lr.addDay(day);
        return lr;
    }
}
