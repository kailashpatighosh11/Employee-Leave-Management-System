package com.company.leavemanagement.dto.employee;

import com.company.leavemanagement.entity.LeaveBalance;
import com.company.leavemanagement.entity.LeaveType;

public record LeaveBalanceResponse(
        LeaveType leaveType,
        int leaveYear,
        int totalAllocated,
        int usedDays,
        int remainingDays
) {
    public static LeaveBalanceResponse from(LeaveBalance balance) {
        return new LeaveBalanceResponse(
                balance.getLeaveType(),
                balance.getLeaveYear(),
                balance.getTotalAllocated(),
                balance.getUsedDays(),
                balance.getRemainingDays()
        );
    }
}

