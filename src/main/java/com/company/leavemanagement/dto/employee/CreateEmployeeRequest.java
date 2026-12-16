package com.company.leavemanagement.dto.employee;

import com.company.leavemanagement.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateEmployeeRequest(
        @NotBlank(message = "Employee code is required")
        @Size(min = 3, max = 30, message = "Employee code must be between 3 and 30 characters")
        @Pattern(regexp = "^[A-Za-z0-9-]+$", message = "Employee code may only contain letters, digits, and hyphens")
        String employeeCode,

        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 100, message = "Password must be at least 8 characters long")
        String password,

        @NotBlank(message = "Department is required")
        @Size(min = 2, max = 80, message = "Department must be between 2 and 80 characters")
        String department,

        @NotNull(message = "Role is required")
        Role role
) {
}

