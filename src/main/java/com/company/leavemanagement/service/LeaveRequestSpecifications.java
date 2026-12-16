package com.company.leavemanagement.service;

import com.company.leavemanagement.entity.LeaveRequest;
import com.company.leavemanagement.entity.LeaveStatus;
import com.company.leavemanagement.entity.LeaveType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public final class LeaveRequestSpecifications {

    private LeaveRequestSpecifications() {
    }

    public static Specification<LeaveRequest> withFilters(
            Long employeeId,
            LeaveStatus status,
            LeaveType leaveType
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (employeeId != null) {
                predicates.add(cb.equal(root.get("employee").get("id"), employeeId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (leaveType != null) {
                predicates.add(cb.equal(root.get("leaveType"), leaveType));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}

