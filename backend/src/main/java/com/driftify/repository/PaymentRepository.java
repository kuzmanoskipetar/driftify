package com.driftify.repository;

import com.driftify.model.Payment;
import com.driftify.model.enumeration.PaymentProvider;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByRentalId(Long rentalId);

    boolean existsByRentalId(Long rentalId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT payment
            FROM Payment payment
            WHERE payment.id = :paymentId
            """)
    Optional<Payment> findByIdForProviderReferenceUpdate(@Param("paymentId") Long paymentId);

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
