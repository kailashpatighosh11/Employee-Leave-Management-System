package com.company.leavemanagement.dto.leave;

import com.company.leavemanagement.entity.LeaveRequest;
import com.company.leavemanagement.entity.LeaveStatus;
import com.company.leavemanagement.entity.LeaveType;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record LeaveRequestResponse(
        Long id,
        Long employeeId,
        String employeeCode,
        String employeeName,
        String department,
        LeaveType leaveType,
        LocalDate startDate,
        LocalDate endDate,
        int totalDays,
        String reason,
        LeaveStatus status,
        Long reviewedById,
        String reviewedByName,
        String reviewComment,
        LocalDateTime reviewedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static LeaveRequestResponse from(LeaveRequest request) {
        return new LeaveRequestResponse(
                request.getId(),
                request.getEmployee().getId(),
                request.getEmployee().getEmployeeCode(),
                request.getEmployee().getFullName(),
                request.getEmployee().getDepartment(),
                request.getLeaveType(),
                request.getStartDate(),
                request.getEndDate(),
                request.getTotalDays(),
                request.getReason(),
                request.getStatus(),
                request.getReviewedBy() != null ? request.getReviewedBy().getId() : null,
                request.getReviewedBy() != null ? request.getReviewedBy().getFullName() : null,
                request.getReviewComment(),
                request.getReviewedAt(),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }
}

