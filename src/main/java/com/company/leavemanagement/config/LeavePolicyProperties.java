package com.company.leavemanagement.config;

import com.company.leavemanagement.entity.LeaveType;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.leave")
public record LeavePolicyProperties(
        int maxDaysPerRequest,
        int defaultAnnualDays,
        int defaultSickDays,
        int defaultCasualDays
) {
    public int defaultAllocationFor(LeaveType leaveType) {
        return switch (leaveType) {
            case ANNUAL -> defaultAnnualDays;
            case SICK -> defaultSickDays;
            case CASUAL -> defaultCasualDays;
            case UNPAID -> 0;
        };
    }
}

