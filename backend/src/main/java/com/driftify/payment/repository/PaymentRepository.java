package com.driftify.payment.repository;

import com.driftify.payment.model.Payment;
import com.driftify.payment.model.enumeration.PaymentProvider;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.service.PaymentExpirationCandidate;
import com.driftify.payment.service.PaymentCancellationCandidate;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRentalId(Long rentalId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT payment
            FROM Payment payment
            WHERE payment.rental.id = :rentalId
            """)
    Optional<Payment> findByRentalIdForUpdate(@Param("rentalId") Long rentalId);

    boolean existsByRentalId(Long rentalId);

    boolean existsByRentalIdAndStatus(Long rentalId, PaymentState status);

    @Query("""
            SELECT COALESCE(SUM(payment.grossAmount - payment.refundedAmount), 0)
            FROM Payment payment
            WHERE payment.rental.car.owner.id = :ownerId
              AND payment.status IN (
                  com.driftify.payment.model.enumeration.PaymentState.SUCCEEDED,
                  com.driftify.payment.model.enumeration.PaymentState.REFUND_PENDING,
                  com.driftify.payment.model.enumeration.PaymentState.PARTIALLY_REFUNDED,
                  com.driftify.payment.model.enumeration.PaymentState.REFUNDED
              )
            """)
    BigDecimal calculateNetRevenueForOwner(@Param("ownerId") Long ownerId);

    @Query("""
            SELECT COALESCE(SUM(payment.grossAmount - payment.refundedAmount), 0)
            FROM Payment payment
            WHERE payment.rental.renter.id = :renterId
              AND payment.status IN (
                  com.driftify.payment.model.enumeration.PaymentState.SUCCEEDED,
                  com.driftify.payment.model.enumeration.PaymentState.REFUND_PENDING,
                  com.driftify.payment.model.enumeration.PaymentState.PARTIALLY_REFUNDED,
                  com.driftify.payment.model.enumeration.PaymentState.REFUNDED
              )
            """)
    BigDecimal calculateNetSpentByRenter(@Param("renterId") Long renterId);

    @Query("""
            SELECT new com.driftify.payment.service.PaymentExpirationCandidate(
                payment.id,
                rental.id,
                car.id,
                payment.provider,
                payment.providerPaymentId
            )
            FROM Payment payment
            JOIN payment.rental rental
            JOIN rental.car car
            WHERE payment.status = com.driftify.payment.model.enumeration.PaymentState.REQUIRES_PAYMENT
              AND payment.paymentDueAt <= :expirationTime
            ORDER BY payment.paymentDueAt ASC, payment.id ASC
            """)
    List<PaymentExpirationCandidate> findExpirationCandidates(
            @Param("expirationTime") LocalDateTime expirationTime,
            Pageable pageable
    );

    @Query("""
            SELECT new com.driftify.payment.service.PaymentCancellationCandidate(
                payment.id,
                payment.provider,
                payment.providerPaymentId
            )
            FROM Payment payment
            WHERE payment.status = com.driftify.payment.model.enumeration.PaymentState.CANCELLED
              AND payment.providerPaymentId IS NOT NULL
              AND payment.providerCancelledAt IS NULL
              AND COALESCE(payment.providerCancellationCheckedAt, payment.cancelledAt) <= :recoveryCutoff
            ORDER BY COALESCE(payment.providerCancellationCheckedAt, payment.cancelledAt) ASC, payment.id ASC
            """)
    List<PaymentCancellationCandidate> findProviderCancellationCandidates(
            @Param("recoveryCutoff") LocalDateTime recoveryCutoff,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT payment
            FROM Payment payment
            WHERE payment.id = :paymentId
            """)
    Optional<Payment> findByIdForUpdate(@Param("paymentId") Long paymentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT payment
            FROM Payment payment
            WHERE payment.provider = :provider
              AND payment.providerPaymentId = :providerPaymentId
            """)
    Optional<Payment> findByProviderReferenceForWebhookUpdate(
            @Param("provider") PaymentProvider provider,
            @Param("providerPaymentId") String providerPaymentId
    );
}
