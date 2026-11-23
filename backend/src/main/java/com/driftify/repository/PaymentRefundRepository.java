package com.driftify.repository;

import com.driftify.model.PaymentRefund;
import com.driftify.model.enumeration.PaymentProvider;
import com.driftify.model.enumeration.RefundState;
import com.driftify.service.payment.PaymentRefundRecoveryCandidate;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRefundRepository extends JpaRepository<PaymentRefund, Long> {

    Optional<PaymentRefund> findByProviderAndProviderRefundId(PaymentProvider provider, String providerRefundId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT refund
            FROM PaymentRefund refund
            WHERE refund.id = :refundId
            """)
    Optional<PaymentRefund> findByIdForUpdate(@Param("refundId") Long refundId);

    @Query("""
            SELECT new com.driftify.service.payment.PaymentRefundRecoveryCandidate(
                refund.id,
                payment.id
            )
            FROM PaymentRefund refund
            JOIN refund.payment payment
            WHERE refund.status = com.driftify.model.enumeration.RefundState.REQUESTED
              AND refund.providerRefundId IS NULL
              AND refund.initiatedAt <= :recoveryCutoff
            ORDER BY refund.initiatedAt ASC, refund.id ASC
            """)
    List<PaymentRefundRecoveryCandidate> findRecoveryCandidates(
            @Param("recoveryCutoff") LocalDateTime recoveryCutoff,
            Pageable pageable
    );

    @Query("""
            SELECT COALESCE(SUM(refund.amount), 0)
            FROM PaymentRefund refund
            WHERE refund.payment.id = :paymentId
              AND refund.status IN :statuses
            """)
    BigDecimal calculateRefundAmountByStatuses(
            @Param("paymentId") Long paymentId,
            @Param("statuses") Collection<RefundState> statuses
    );
}
