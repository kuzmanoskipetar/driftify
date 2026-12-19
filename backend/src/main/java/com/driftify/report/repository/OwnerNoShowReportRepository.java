package com.driftify.report.repository;

import com.driftify.report.model.OwnerNoShowReport;
import com.driftify.report.model.enumeration.OwnerNoShowReportStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface OwnerNoShowReportRepository extends JpaRepository<OwnerNoShowReport, Long> {

    boolean existsByRentalId(Long rentalId);

    Page<OwnerNoShowReport> findByReporterId(Long reporterId, Pageable pageable);

    Page<OwnerNoShowReport> findByStatus(OwnerNoShowReportStatus status, Pageable pageable);

    Optional<OwnerNoShowReport> findByIdAndReporterId(Long reportId, Long reporterId);

    @Query("""
            SELECT report.rental.id
            FROM OwnerNoShowReport report
            WHERE report.id = :reportId
            """)
    Optional<Long> findRentalIdById(@Param("reportId") Long reportId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT report
            FROM OwnerNoShowReport report
            WHERE report.id = :reportId
            """)
    Optional<OwnerNoShowReport> findByIdForUpdate(@Param("reportId") Long reportId);
}
