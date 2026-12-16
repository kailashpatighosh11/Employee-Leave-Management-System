package com.company.leavemanagement.dto.employee;

import jakarta.validation.constraints.NotNull;

public record UpdateEmployeeStatusRequest(
        @NotNull(message = "Active status is required")
        Boolean active
) {
}

