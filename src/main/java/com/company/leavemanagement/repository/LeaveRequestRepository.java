package com.company.leavemanagement.repository;

import com.company.leavemanagement.entity.LeaveRequest;
import com.company.leavemanagement.entity.LeaveStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    @Override
    @EntityGraph(attributePaths = {"employee", "reviewedBy"})
    Page<LeaveRequest> findAll(Specification<LeaveRequest> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"employee", "reviewedBy"})
    Optional<LeaveRequest> findWithDetailsById(Long id);

    @Query("""
            SELECT CASE WHEN COUNT(lr) > 0 THEN true ELSE false END
            FROM LeaveRequest lr
            WHERE lr.employee.id = :employeeId
              AND lr.status IN :activeStatuses
              AND lr.startDate <= :endDate
              AND lr.endDate >= :startDate
            """)
    boolean existsOverlappingLeave(
            @Param("employeeId") Long employeeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("activeStatuses") Collection<LeaveStatus> activeStatuses
    );
}

