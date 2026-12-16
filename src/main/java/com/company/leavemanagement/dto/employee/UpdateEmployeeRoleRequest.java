package com.company.leavemanagement.dto.employee;

import com.company.leavemanagement.entity.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateEmployeeRoleRequest(
        @NotNull(message = "Role is required")
        Role role
) {
}

