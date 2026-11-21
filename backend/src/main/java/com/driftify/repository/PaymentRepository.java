package com.driftify.repository;

import com.driftify.model.Payment;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.model.enumeration.PaymentState;
import com.driftify.service.payment.PaymentExpirationCandidate;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRentalId(Long rentalId);

    boolean existsByRentalId(Long rentalId);

    boolean existsByRentalIdAndStatus(Long rentalId, PaymentState status);

    @Query("""
            SELECT new com.driftify.service.payment.PaymentExpirationCandidate(
                payment.id,
                rental.id,
                car.id,
                payment.provider,
                payment.providerPaymentId
            )
            FROM Payment payment
            JOIN payment.rental rental
            JOIN rental.car car
            WHERE payment.status = com.driftify.model.enumeration.PaymentState.REQUIRES_PAYMENT
              AND payment.paymentDueAt <= :expirationTime
            ORDER BY payment.paymentDueAt ASC, payment.id ASC
            """)
    List<PaymentExpirationCandidate> findExpirationCandidates(
            @Param("expirationTime") LocalDateTime expirationTime,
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
