package com.company.leavemanagement.dto.leave;

import jakarta.validation.constraints.Size;

public record LeaveReviewRequest(
        @Size(max = 500, message = "Review comment must not exceed 500 characters")
        String comment
) {
}

