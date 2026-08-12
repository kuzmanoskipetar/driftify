package com.driftify.repository;

import com.driftify.model.Rental;
import com.driftify.model.enumeration.RentalStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface RentalRepository extends JpaRepository<Rental, Long> {

    @EntityGraph(attributePaths = {"car", "renter"})
    List<Rental> findByRenterId(Long userId);

    @EntityGraph(attributePaths = {"car", "renter"})
    List<Rental> findByCarOwnerId(Long ownerId);

    long countByCarOwnerIdAndStatus(Long ownerId, RentalStatus status);

    long countByCarOwnerIdAndStatusIn(Long ownerId, Collection<RentalStatus> statuses);

    long countByRenterIdAndStatus(Long renterId, RentalStatus status);

    long countByRenterIdAndStatusIn(Long renterId, Collection<RentalStatus> statuses);

    long countByRenterId(Long renterId);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Rental rental
            SET rental.status = :unavailableStatus,
                rental.statusUpdatedAt = :updatedAt
            WHERE rental.car.id = :carId
              AND rental.status = :pendingStatus
            """)
    void markPendingRentalsAsUnavailableForDeactivatedCar(
            @Param("carId") Long carId,
            @Param("pendingStatus") RentalStatus pendingStatus,
            @Param("unavailableStatus") RentalStatus unavailableStatus,
            @Param("updatedAt") LocalDateTime updatedAt
    );

    @Query("""
            SELECT COALESCE(SUM(r.totalPrice), 0)
            FROM Rental r
            WHERE r.car.owner.id = :ownerId
              AND r.status = :status
            """)
    BigDecimal calculateTotalRevenueForOwner(@Param("ownerId") Long ownerId, @Param("status") RentalStatus status);

    @Query("""
            SELECT COALESCE(SUM(r.totalPrice), 0)
            FROM Rental r
            WHERE r.renter.id = :renterId
              AND r.status = :status
            """)
    BigDecimal calculateTotalSpentByRenterAndStatus(@Param("renterId") Long renterId, @Param("status") RentalStatus status);

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Rental rental
            SET rental.status = :unavailableStatus,
                rental.statusUpdatedAt = :updatedAt
            WHERE rental.car.id = :carId
              AND rental.id <> :approvedRentalId
              AND rental.status = :pendingStatus
              AND rental.startDate < :approvedEndDate
              AND rental.endDate > :approvedStartDate
            """)
    void markOverlappingPendingRentalsAsUnavailable(
            @Param("carId") Long carId,
            @Param("approvedRentalId") Long approvedRentalId,
            @Param("approvedStartDate") LocalDate approvedStartDate,
            @Param("approvedEndDate") LocalDate approvedEndDate,
            @Param("pendingStatus") RentalStatus pendingStatus,
            @Param("unavailableStatus") RentalStatus unavailableStatus,
            @Param("updatedAt") LocalDateTime updatedAt
    );

    @Modifying(flushAutomatically = true)
    @Query("""
            UPDATE Rental rental
            SET rental.status = :unavailableStatus,
                rental.statusUpdatedAt = :updatedAt
            WHERE rental.car.id = :carId
              AND rental.status = :pendingStatus
              AND rental.startDate < :blockedEndDate
              AND rental.endDate > :blockedStartDate
            """)
    void markPendingRentalsAsUnavailableForBlockedPeriod(
            @Param("carId") Long carId,
            @Param("blockedStartDate") LocalDate blockedStartDate,
            @Param("blockedEndDate") LocalDate blockedEndDate,
            @Param("pendingStatus") RentalStatus pendingStatus,
            @Param("unavailableStatus") RentalStatus unavailableStatus,
            @Param("updatedAt") LocalDateTime updatedAt
    );

    @Modifying
    @Query("""
            UPDATE Rental rental
            SET rental.status = :expiredStatus,
                rental.statusUpdatedAt = :expiredAt
            WHERE rental.status = :pendingStatus
              AND rental.startDate < :today
            """)
    void expirePendingRentalsStartingBefore(
            @Param("today") LocalDate today,
            @Param("pendingStatus") RentalStatus pendingStatus,
            @Param("expiredStatus") RentalStatus expiredStatus,
            @Param("expiredAt") LocalDateTime expiredAt
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT rental
            FROM Rental rental
            WHERE rental.id = :rentalId
            """)
    Optional<Rental> findByIdForStatusUpdate(@Param("rentalId") Long rentalId);
}
