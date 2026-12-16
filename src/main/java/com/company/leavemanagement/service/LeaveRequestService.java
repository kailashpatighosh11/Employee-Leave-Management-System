package com.company.leavemanagement.service;

import com.company.leavemanagement.config.LeavePolicyProperties;
import com.company.leavemanagement.dto.leave.LeaveApplyRequest;
import com.company.leavemanagement.dto.leave.LeaveRequestResponse;
import com.company.leavemanagement.dto.leave.LeaveReviewRequest;
import com.company.leavemanagement.dto.leave.PagedResponse;
import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.LeaveBalance;
import com.company.leavemanagement.entity.LeaveRequest;
import com.company.leavemanagement.entity.LeaveStatus;
import com.company.leavemanagement.entity.LeaveType;
import com.company.leavemanagement.exception.InsufficientLeaveBalanceException;
import com.company.leavemanagement.exception.InvalidLeaveRequestException;
import com.company.leavemanagement.exception.LeaveConflictException;
import com.company.leavemanagement.exception.ResourceNotFoundException;
import com.company.leavemanagement.exception.UnauthorizedActionException;
import com.company.leavemanagement.repository.LeaveRequestRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class LeaveRequestService {

    private static final List<LeaveStatus> BLOCKING_STATUSES = List.of(LeaveStatus.PENDING, LeaveStatus.APPROVED);

    private final LeaveRequestRepository leaveRequestRepository;
    private final EmployeeService employeeService;
    private final LeaveBalanceService leaveBalanceService;
    private final LeavePolicyProperties leavePolicyProperties;
    private final Clock clock;

    public LeaveRequestService(
            LeaveRequestRepository leaveRequestRepository,
            EmployeeService employeeService,
            LeaveBalanceService leaveBalanceService,
            LeavePolicyProperties leavePolicyProperties,
            Clock clock
    ) {
        this.leaveRequestRepository = leaveRequestRepository;
        this.employeeService = employeeService;
        this.leaveBalanceService = leaveBalanceService;
        this.leavePolicyProperties = leavePolicyProperties;
        this.clock = clock;
    }

    @Transactional
    public LeaveRequestResponse submitLeaveRequest(Long employeeId, LeaveApplyRequest request) {
        Employee employee = employeeService.findEntityById(employeeId);
        if (!employee.isActive()) {
            throw new UnauthorizedActionException("Inactive employees cannot submit leave requests");
        }

        validateDates(request.startDate(), request.endDate());

        int workingDays = calculateWorkingDays(request.startDate(), request.endDate());
        if (workingDays == 0) {
            throw new InvalidLeaveRequestException("Selected date range contains no working days (weekends only)");
        }
        if (workingDays > leavePolicyProperties.maxDaysPerRequest()) {
            throw new InvalidLeaveRequestException(
                    "Leave request cannot exceed " + leavePolicyProperties.maxDaysPerRequest() + " working days per application"
            );
        }

        boolean hasOverlap = leaveRequestRepository.existsOverlappingLeave(
                employeeId,
                request.startDate(),
                request.endDate(),
                BLOCKING_STATUSES
        );
        if (hasOverlap) {
            throw new LeaveConflictException(
                    "You already have a pending or approved leave request overlapping the selected dates"
            );
        }

        if (request.leaveType().isBalanceTracked()) {
            int leaveYear = request.startDate().getYear();
            LeaveBalance balance = leaveBalanceService.getOrCreateBalance(employee, request.leaveType(), leaveYear);
            if (balance.getRemainingDays() < workingDays) {
                throw new InsufficientLeaveBalanceException(
                        String.format("Insufficient %s leave balance for %d. Available: %d day(s), Requested: %d day(s)",
                                request.leaveType(), leaveYear, balance.getRemainingDays(), workingDays)
                );
            }
        }

        LeaveRequest leaveRequest = new LeaveRequest(
                employee,
                request.leaveType(),
                request.startDate(),
                request.endDate(),
                workingDays,
                request.reason().trim()
        );
        return LeaveRequestResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    @Transactional(readOnly = true)
    public PagedResponse<LeaveRequestResponse> getMyLeaveHistory(
            Long employeeId,
            LeaveStatus status,
            LeaveType leaveType,
            Pageable pageable
    ) {
        Page<LeaveRequestResponse> page = leaveRequestRepository
                .findAll(LeaveRequestSpecifications.withFilters(employeeId, status, leaveType), pageable)
                .map(LeaveRequestResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public LeaveRequestResponse getMyLeaveById(Long employeeId, Long leaveId) {
        LeaveRequest leaveRequest = findLeaveWithDetails(leaveId);
        if (!leaveRequest.getEmployee().getId().equals(employeeId)) {
            throw new UnauthorizedActionException("You are not allowed to view another employee's leave request");
        }
        return LeaveRequestResponse.from(leaveRequest);
    }

    @Transactional
    public LeaveRequestResponse cancelMyLeave(Long employeeId, Long leaveId) {
        LeaveRequest leaveRequest = findLeaveWithDetails(leaveId);
        if (!leaveRequest.getEmployee().getId().equals(employeeId)) {
            throw new UnauthorizedActionException("You are not allowed to cancel another employee's leave request");
        }

        LocalDate today = LocalDate.now(clock);
        if (leaveRequest.getStatus() == LeaveStatus.PENDING) {
            leaveRequest.setStatus(LeaveStatus.CANCELLED);
        } else if (leaveRequest.getStatus() == LeaveStatus.APPROVED) {
            if (!today.isBefore(leaveRequest.getStartDate())) {
                throw new InvalidLeaveRequestException(
                        "Approved leave requests can only be cancelled before the leave start date"
                );
            }
            leaveBalanceService.restoreBalance(
                    leaveRequest.getEmployee(),
                    leaveRequest.getLeaveType(),
                    leaveRequest.getStartDate().getYear(),
                    leaveRequest.getTotalDays()
            );
            leaveRequest.setStatus(LeaveStatus.CANCELLED);
        } else {
            throw new InvalidLeaveRequestException(
                    "Only PENDING or upcoming APPROVED leave requests can be cancelled; current status is "
                            + leaveRequest.getStatus()
            );
        }

        return LeaveRequestResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    @Transactional(readOnly = true)
    public PagedResponse<LeaveRequestResponse> getAllLeavesForAdmin(
            Long employeeId,
            LeaveStatus status,
            LeaveType leaveType,
            Pageable pageable
    ) {
        Page<LeaveRequestResponse> page = leaveRequestRepository
                .findAll(LeaveRequestSpecifications.withFilters(employeeId, status, leaveType), pageable)
                .map(LeaveRequestResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional(readOnly = true)
    public LeaveRequestResponse getLeaveByIdForAdmin(Long leaveId) {
        return LeaveRequestResponse.from(findLeaveWithDetails(leaveId));
    }

    @Transactional
    public LeaveRequestResponse approveLeave(Long adminId, Long leaveId, LeaveReviewRequest reviewRequest) {
        LeaveRequest leaveRequest = getPendingLeaveForReview(adminId, leaveId, "approve");
        Employee admin = employeeService.findEntityById(adminId);

        leaveBalanceService.deductBalance(
                leaveRequest.getEmployee(),
                leaveRequest.getLeaveType(),
                leaveRequest.getStartDate().getYear(),
                leaveRequest.getTotalDays()
        );

        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setReviewedBy(admin);
        leaveRequest.setReviewComment(normalizeComment(reviewRequest));
        leaveRequest.setReviewedAt(LocalDateTime.now(clock));

        return LeaveRequestResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    @Transactional
    public LeaveRequestResponse rejectLeave(Long adminId, Long leaveId, LeaveReviewRequest reviewRequest) {
        String comment = normalizeComment(reviewRequest);
        if (comment == null || comment.isBlank()) {
            throw new InvalidLeaveRequestException("A review comment is required when rejecting a leave request");
        }

        LeaveRequest leaveRequest = getPendingLeaveForReview(adminId, leaveId, "reject");
        Employee admin = employeeService.findEntityById(adminId);

        leaveRequest.setStatus(LeaveStatus.REJECTED);
        leaveRequest.setReviewedBy(admin);
        leaveRequest.setReviewComment(comment);
        leaveRequest.setReviewedAt(LocalDateTime.now(clock));

        return LeaveRequestResponse.from(leaveRequestRepository.save(leaveRequest));
    }

    public int calculateWorkingDays(LocalDate startDate, LocalDate endDate) {
        int workingDays = 0;
        LocalDate current = startDate;
        while (!current.isAfter(endDate)) {
            DayOfWeek day = current.getDayOfWeek();
            if (day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY) {
                workingDays++;
            }
            current = current.plusDays(1);
        }
        return workingDays;
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        LocalDate today = LocalDate.now(clock);
        if (startDate.isBefore(today)) {
            throw new InvalidLeaveRequestException("Leave start date cannot be in the past");
        }
        if (endDate.isBefore(startDate)) {
            throw new InvalidLeaveRequestException("Leave end date cannot be earlier than start date");
        }
        if (startDate.getYear() != endDate.getYear()) {
            throw new InvalidLeaveRequestException(
                    "Leave requests cannot span across calendar years; submit separate requests per year"
            );
        }
    }

    private LeaveRequest getPendingLeaveForReview(Long adminId, Long leaveId, String action) {
        LeaveRequest leaveRequest = findLeaveWithDetails(leaveId);
        if (leaveRequest.getEmployee().getId().equals(adminId)) {
            throw new UnauthorizedActionException("Admins cannot " + action + " their own leave requests");
        }
        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
            throw new InvalidLeaveRequestException(
                    "Only PENDING leave requests can be reviewed; current status is " + leaveRequest.getStatus()
            );
        }
        return leaveRequest;
    }

    private LeaveRequest findLeaveWithDetails(Long leaveId) {
        return leaveRequestRepository.findWithDetailsById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found with id: " + leaveId));
    }

    private String normalizeComment(LeaveReviewRequest reviewRequest) {
        if (reviewRequest == null || reviewRequest.comment() == null) {
            return null;
        }
        String trimmed = reviewRequest.comment().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

