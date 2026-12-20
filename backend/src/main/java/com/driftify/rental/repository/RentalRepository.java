package com.driftify.rental.repository;

import com.driftify.rental.model.Rental;
import com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.repository.projection.RentalDashboardStats;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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

    @Query("""
            SELECT COUNT(rental)
            FROM Rental rental
            WHERE rental.car.id = :carId
              AND rental.status = com.driftify.rental.model.enumeration.RentalStatus.PENDING
              AND rental.startDate < :blockedEndDate
              AND rental.endDate > :blockedStartDate
            """)
    long countPendingRentalsOverlappingPeriod(
            @Param("carId") Long carId,
            @Param("blockedStartDate") LocalDate blockedStartDate,
            @Param("blockedEndDate") LocalDate blockedEndDate
    );

    @Query(value = """
            SELECT new com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO(
                   rental.id,
                   rental.renter.id,
                   CONCAT(rental.renter.firstName, ' ', rental.renter.lastName),
                   rental.renter.profilePictureURL,
                   rental.startDate,
                   rental.endDate,
                   rental.totalDays,
                   rental.totalPrice,
                   rental.createdAt
            )
            FROM Rental rental
            WHERE rental.car.id = :carId
              AND rental.status = com.driftify.rental.model.enumeration.RentalStatus.PENDING
              AND rental.startDate < :blockedEndDate
              AND rental.endDate > :blockedStartDate
            """, countQuery = """
            SELECT COUNT(rental)
            FROM Rental rental
            WHERE rental.car.id = :carId
              AND rental.status = com.driftify.rental.model.enumeration.RentalStatus.PENDING
              AND rental.startDate < :blockedEndDate
              AND rental.endDate > :blockedStartDate
            """)
    Page<AvailabilityConflictRentalResponseDTO> findPendingRentalsOverlappingPeriod(
            @Param("carId") Long carId,
            @Param("blockedStartDate") LocalDate blockedStartDate,
            @Param("blockedEndDate") LocalDate blockedEndDate,
            Pageable pageable
    );

    @Query("""
            SELECT COUNT(rental) AS totalRentals,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.PENDING THEN 1 ELSE 0 END), 0) AS pendingRequests,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.APPROVED THEN 1 ELSE 0 END), 0) AS upcomingRentals,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.PICKED_UP THEN 1 ELSE 0 END), 0) AS ongoingRentals,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.RETURNED THEN 1 ELSE 0 END), 0) AS awaitingCompletion,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.COMPLETED THEN 1 ELSE 0 END), 0) AS completedRentals
            FROM Rental rental
            WHERE rental.car.owner.id = :ownerId
            """)
    RentalDashboardStats findDashboardStatsByCarOwnerId(@Param("ownerId") Long ownerId);

    @Query("""
            SELECT COUNT(rental) AS totalRentals,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.PENDING THEN 1 ELSE 0 END), 0) AS pendingRequests,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.APPROVED THEN 1 ELSE 0 END), 0) AS upcomingRentals,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.PICKED_UP THEN 1 ELSE 0 END), 0) AS ongoingRentals,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.RETURNED THEN 1 ELSE 0 END), 0) AS awaitingCompletion,
                   COALESCE(SUM(CASE WHEN rental.status = com.driftify.rental.model.enumeration.RentalStatus.COMPLETED THEN 1 ELSE 0 END), 0) AS completedRentals
            FROM Rental rental
            WHERE rental.renter.id = :renterId
            """)
    RentalDashboardStats findDashboardStatsByRenterId(@Param("renterId") Long renterId);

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
    int markPendingRentalsAsUnavailableForBlockedPeriod(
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
    int expirePendingRentalsStartingBefore(
            @Param("today") LocalDate today,
            @Param("expiredAt") LocalDateTime expiredAt
    );

    @Modifying(flushAutomatically = true)
    @Query(value = """
            WITH no_show_candidates AS (
                SELECT rental.id
                FROM rentals rental
                WHERE rental.status = 'APPROVED'
                  AND rental.scheduled_return_at <= :noShowAt
                  AND EXISTS (
                      SELECT 1
                      FROM payments payment
                      WHERE payment.rental_id = rental.id
                        AND payment.status = 'SUCCEEDED'
                  )
                ORDER BY rental.scheduled_return_at, rental.id
                LIMIT :batchSize
                FOR UPDATE SKIP LOCKED
            ),
            updated_rentals AS (
                UPDATE rentals rental
                SET status = 'NO_SHOW',
                    status_updated_at = :noShowAt
                FROM no_show_candidates candidate
                WHERE rental.id = candidate.id
                  AND rental.status = 'APPROVED'
                  AND rental.scheduled_return_at <= :noShowAt
                RETURNING rental.id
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
                   'APPROVED',
                   'NO_SHOW',
                   'SYSTEM',
                   :noShowAt
            FROM updated_rentals
            """, nativeQuery = true)
    int markPaidApprovedRentalsAsNoShow(
            @Param("noShowAt") LocalDateTime noShowAt,
            @Param("batchSize") int batchSize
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
