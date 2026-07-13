package com.example.attendance.leave.service;

import com.example.attendance.attendance.entity.AttendanceRecord;
import com.example.attendance.attendance.repository.AttendanceRecordRepository;
import com.example.attendance.employee.entity.Employee;
import com.example.attendance.employee.repository.EmployeeRepository;
import com.example.attendance.leave.dto.LeaveCreateRequest;
import com.example.attendance.leave.dto.LeaveResponse;
import com.example.attendance.leave.dto.PendingLeaveResponse;
import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveRequestDay;
import com.example.attendance.leave.entity.LeaveStatus;
import com.example.attendance.leave.entity.LeaveUnit;
import com.example.attendance.leave.repository.LeaveRequestRepository;
import com.example.attendance.notification.entity.NotificationType;
import com.example.attendance.notification.service.NotificationService;
import com.github.f4b6a3.uuid.UuidCreator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class LeaveServiceImpl implements LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final AttendanceRecordRepository attendanceRecordRepository;
    private final EmployeeRepository employeeRepository;
    private final NotificationService notificationService;

    public LeaveServiceImpl(
            LeaveRequestRepository leaveRequestRepository,
            AttendanceRecordRepository attendanceRecordRepository,
            EmployeeRepository employeeRepository,
            NotificationService notificationService) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.attendanceRecordRepository = attendanceRecordRepository;
        this.employeeRepository = employeeRepository;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public LeaveResponse create(UUID requesterId, LeaveCreateRequest request) {
        Employee requester = findEmployeeOrThrow(requesterId);

        if (!request.startDate().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("過去の日付には申請できません");
        }

        for (var day : request.days()) {
            if (leaveRequestRepository.existsOverlapping(
                    requesterId, day.date(),
                    List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED))) {
                throw new IllegalStateException(
                        "重複する申請があります: " + day.date());
            }
        }

        var leaveRequest = LeaveRequest.builder()
                .id(UuidCreator.getTimeOrderedEpoch())
                .requester(requester)
                .leaveType(request.leaveType())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .reason(request.reason())
                .status(LeaveStatus.PENDING)
                .build();

        for (var dayDto : request.days()) {
            var day = LeaveRequestDay.builder()
                    .id(UuidCreator.getTimeOrderedEpoch())
                    .leaveRequest(leaveRequest)
                    .leaveDate(dayDto.date())
                    .leaveUnit(dayDto.unit())
                    .build();
            leaveRequest.addDay(day);
        }

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);

        notifyManager(requester, saved);

        return LeaveResponse.from(saved);
    }

    @Override
    public List<LeaveResponse> findByRequester(UUID requesterId, LeaveStatus status) {
        List<LeaveRequest> requests;
        if (status != null) {
            requests = leaveRequestRepository
                    .findByRequesterIdAndStatusOrderByCreatedAtDesc(requesterId, status);
        } else {
            requests = leaveRequestRepository
                    .findByRequesterIdOrderByCreatedAtDesc(requesterId);
        }
        return requests.stream().map(LeaveResponse::from).toList();
    }

    @Override
    public List<PendingLeaveResponse> findPending(UUID managerId) {
        Employee manager = findEmployeeOrThrow(managerId);
        UUID departmentId = manager.getDepartment().getId();
        return leaveRequestRepository
                .findByRequesterDepartmentIdAndStatusOrderByCreatedAtDesc(departmentId, LeaveStatus.PENDING)
                .stream()
                .map(PendingLeaveResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public LeaveResponse approve(UUID leaveId, UUID approverId, Long version) {
        LeaveRequest leaveRequest = findLeaveRequestOrThrow(leaveId);
        Employee approver = findEmployeeOrThrow(approverId);

        validateApprover(leaveRequest, approver);
        validateVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setApprover(approver);

        for (var day : leaveRequest.getDays()) {
            var record = AttendanceRecord.builder()
                    .id(UuidCreator.getTimeOrderedEpoch())
                    .employee(leaveRequest.getRequester())
                    .workDate(day.getLeaveDate())
                    .leaveType(leaveRequest.getLeaveType())
                    .leaveUnit(day.getLeaveUnit())
                    .corrected(false)
                    .build();
            attendanceRecordRepository.save(record);
        }

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);

        notificationService.create(
                leaveRequest.getRequester().getId(),
                NotificationType.LEAVE_APPROVED,
                "休暇申請が承認されました",
                leaveRequest.getLeaveType().displayName() + " "
                        + leaveRequest.getStartDate() + "〜" + leaveRequest.getEndDate(),
                leaveRequest.getId());

        return LeaveResponse.from(saved);
    }

    @Override
    @Transactional
    public LeaveResponse reject(UUID leaveId, UUID approverId, String reason, Long version) {
        LeaveRequest leaveRequest = findLeaveRequestOrThrow(leaveId);
        Employee approver = findEmployeeOrThrow(approverId);

        validateApprover(leaveRequest, approver);
        validateVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.REJECTED);
        leaveRequest.setApprover(approver);
        leaveRequest.setRejectReason(reason);

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);

        notificationService.create(
                leaveRequest.getRequester().getId(),
                NotificationType.LEAVE_REJECTED,
                "休暇申請が却下されました",
                reason,
                leaveRequest.getId());

        return LeaveResponse.from(saved);
    }

    @Override
    @Transactional
    public LeaveResponse cancel(UUID leaveId, UUID requesterId, Long version) {
        LeaveRequest leaveRequest = findLeaveRequestOrThrow(leaveId);

        if (leaveRequest.getStatus() != LeaveStatus.APPROVED) {
            throw new IllegalStateException("承認済みの申請のみ取り消しできます");
        }

        UUID actualRequesterId = leaveRequest.getRequester().getId();
        if (!actualRequesterId.equals(requesterId)) {
            Employee canceller = findEmployeeOrThrow(requesterId);
            UUID requesterDeptId = leaveRequest.getRequester().getDepartment().getId();
            if (!canceller.getDepartment().getId().equals(requesterDeptId) || !canceller.isManager()) {
                throw new IllegalArgumentException("申請者本人または所属部署の上長のみ取り消しできます");
            }
        }

        validateVersion(leaveRequest, version);

        leaveRequest.setStatus(LeaveStatus.CANCELLED);

        for (var day : leaveRequest.getDays()) {
            attendanceRecordRepository
                    .findByEmployeeIdAndWorkDateAndLeaveTypeIsNotNull(
                            leaveRequest.getRequester().getId(), day.getLeaveDate())
                    .ifPresent(attendanceRecordRepository::delete);
        }

        LeaveRequest saved = leaveRequestRepository.save(leaveRequest);

        UUID notifyTo = leaveRequest.getApprover() != null
                ? leaveRequest.getApprover().getId()
                : leaveRequest.getRequester().getId();
        notificationService.create(
                notifyTo,
                NotificationType.LEAVE_CANCELLED,
                "休暇が取り消されました",
                leaveRequest.getRequester().getName() + "さんの"
                        + leaveRequest.getLeaveType().displayName() + "が取り消されました",
                leaveRequest.getId());

        return LeaveResponse.from(saved);
    }

    private void validateApprover(LeaveRequest leaveRequest, Employee approver) {
        UUID requesterDeptId = leaveRequest.getRequester().getDepartment().getId();
        UUID approverDeptId = approver.getDepartment().getId();

        if (!requesterDeptId.equals(approverDeptId)) {
            throw new IllegalArgumentException("同じ部署の上長のみ承認できます");
        }
        if (!approver.isManager() && !approver.getId().equals(leaveRequest.getRequester().getId())) {
            throw new IllegalArgumentException("上長権限がありません");
        }
    }

    private void validateVersion(LeaveRequest leaveRequest, Long version) {
        if (!leaveRequest.getVersion().equals(version)) {
            throw new IllegalStateException("この申請は既に更新されています。画面を更新してください");
        }
    }

    private LeaveRequest findLeaveRequestOrThrow(UUID id) {
        return leaveRequestRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("休暇申請が見つかりません: " + id));
    }

    private Employee findEmployeeOrThrow(UUID id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("社員が見つかりません: " + id));
    }

    private void notifyManager(Employee requester, LeaveRequest leaveRequest) {
        if (requester.isManager()) {
            return;
        }
        employeeRepository
                .findByDepartmentIdAndIsManagerTrue(requester.getDepartment().getId())
                .ifPresent(manager -> notificationService.create(
                        manager.getId(),
                        NotificationType.LEAVE_REQUESTED,
                        "休暇申請あり",
                        requester.getName() + "さんが"
                                + leaveRequest.getLeaveType().displayName() + "を申請しました ("
                                + leaveRequest.getStartDate() + "〜" + leaveRequest.getEndDate() + ")",
                        leaveRequest.getId()));
    }
}
