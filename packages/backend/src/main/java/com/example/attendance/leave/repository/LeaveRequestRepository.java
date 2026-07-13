package com.example.attendance.leave.repository;

import com.example.attendance.leave.entity.LeaveRequest;
import com.example.attendance.leave.entity.LeaveStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, UUID> {

    @EntityGraph(attributePaths = {"requester", "requester.department", "approver", "days"})
    List<LeaveRequest> findByRequesterIdOrderByCreatedAtDesc(UUID requesterId);

    @EntityGraph(attributePaths = {"requester", "requester.department", "approver", "days"})
    List<LeaveRequest> findByRequesterIdAndStatusOrderByCreatedAtDesc(UUID requesterId, LeaveStatus status);

    @EntityGraph(attributePaths = {"requester", "requester.department", "approver", "days"})
    List<LeaveRequest> findByRequesterDepartmentIdAndStatusOrderByCreatedAtDesc(UUID departmentId, LeaveStatus status);

    @Query("""
        SELECT CASE WHEN COUNT(d) > 0 THEN true ELSE false END
        FROM LeaveRequestDay d
        JOIN d.leaveRequest lr
        WHERE lr.requester.id = :requesterId
          AND lr.status IN :statuses
          AND d.leaveDate = :date
        """)
    boolean existsOverlapping(
            @Param("requesterId") UUID requesterId,
            @Param("date") LocalDate date,
            @Param("statuses") List<LeaveStatus> statuses);
}
