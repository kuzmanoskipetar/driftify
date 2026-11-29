package com.driftify.repository;

import com.driftify.model.Rental;
import com.driftify.model.enumeration.RentalStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RentalRepository extends JpaRepository<Rental, Long> {

    @EntityGraph(attributePaths = {"car", "renter"})
    Page<Rental> findByRenterId(Long renterId, Pageable pageable);

    @EntityGraph(attributePaths = {"car", "renter"})
    Page<Rental> findByCarOwnerId(Long ownerId, Pageable pageable);

    long countByCarOwnerIdAndStatus(Long ownerId, RentalStatus status);

    long countByRenterIdAndStatus(Long renterId, RentalStatus status);

    long countByRenterId(Long renterId);

    @Modifying(flushAutomatically = true)
    @Query(value = """
            WITH updated_rentals AS (
                UPDATE rentals
                SET status = 'UNAVAILABLE',
                    status_updated_at = :updatedAt
                WHERE car_id = :carId
                  AND status = 'PENDING'
                RETURNING id
            )
            INSERT INTO rental_status_history (
                id,
                rental_id,
                old_status,
                new_status,
                actor_type,
                transitioned_at
            )
            SELECT nextval('rental_status_history_seq'),
                   id,
                   'PENDING',
                   'UNAVAILABLE',
                   'SYSTEM',
                   :updatedAt
            FROM updated_rentals
            """, nativeQuery = true)
    void markPendingRentalsAsUnavailableForDeactivatedCar(
            @Param("carId") Long carId,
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
    @Query(value = """
            WITH updated_rentals AS (
                UPDATE rentals
                SET status = 'UNAVAILABLE',
                    status_updated_at = :updatedAt
                WHERE car_id = :carId
                  AND id <> :approvedRentalId
                  AND status = 'PENDING'
                  AND start_date < :approvedEndDate
                  AND end_date > :approvedStartDate
                RETURNING id
            )
            INSERT INTO rental_status_history (
                id,
                rental_id,
                old_status,
                new_status,
                actor_type,
                transitioned_at
            )
            SELECT nextval('rental_status_history_seq'),
                   id,
                   'PENDING',
                   'UNAVAILABLE',
                   'SYSTEM',
                   :updatedAt
            FROM updated_rentals
            """, nativeQuery = true)
    void markOverlappingPendingRentalsAsUnavailable(
            @Param("carId") Long carId,
            @Param("approvedRentalId") Long approvedRentalId,
            @Param("approvedStartDate") LocalDate approvedStartDate,
            @Param("approvedEndDate") LocalDate approvedEndDate,
            @Param("updatedAt") LocalDateTime updatedAt
    );

    @Modifying(flushAutomatically = true)
    @Query(value = """
            WITH updated_rentals AS (
                UPDATE rentals
                SET status = 'UNAVAILABLE',
                    status_updated_at = :updatedAt
                WHERE car_id = :carId
                  AND status = 'PENDING'
                  AND start_date < :blockedEndDate
                  AND end_date > :blockedStartDate
                RETURNING id
            )
            INSERT INTO rental_status_history (
                id,
                rental_id,
                old_status,
                new_status,
                actor_type,
                transitioned_at
            )
            SELECT nextval('rental_status_history_seq'),
                   id,
                   'PENDING',
                   'UNAVAILABLE',
                   'SYSTEM',
                   :updatedAt
            FROM updated_rentals
            """, nativeQuery = true)
    void markPendingRentalsAsUnavailableForBlockedPeriod(
            @Param("carId") Long carId,
            @Param("blockedStartDate") LocalDate blockedStartDate,
            @Param("blockedEndDate") LocalDate blockedEndDate,
            @Param("updatedAt") LocalDateTime updatedAt
    );

    @Modifying(flushAutomatically = true)
    @Query(value = """
            WITH updated_rentals AS (
                UPDATE rentals
                SET status = 'EXPIRED',
                    status_updated_at = :expiredAt
                WHERE status = 'PENDING'
                  AND start_date < :today
                RETURNING id
            )
            INSERT INTO rental_status_history (
                id,
                rental_id,
                old_status,
                new_status,
                actor_type,
                transitioned_at
            )
            SELECT nextval('rental_status_history_seq'),
                   id,
                   'PENDING',
                   'EXPIRED',
                   'SYSTEM',
                   :expiredAt
            FROM updated_rentals
            """, nativeQuery = true)
    void expirePendingRentalsStartingBefore(
            @Param("today") LocalDate today,
            @Param("expiredAt") LocalDateTime expiredAt
    );

    @Query("""
            SELECT rental.car.id
            FROM Rental rental
            WHERE rental.id = :rentalId
            """)
    Optional<Long> findCarIdByRentalId(@Param("rentalId") Long rentalId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT rental
            FROM Rental rental
            WHERE rental.id = :rentalId
            """)
    Optional<Rental> findByIdForStatusUpdate(@Param("rentalId") Long rentalId);
}
