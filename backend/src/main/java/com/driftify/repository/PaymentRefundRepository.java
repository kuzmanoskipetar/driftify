package com.driftify.repository;

import com.driftify.model.PaymentRefund;
import com.driftify.model.enumeration.PaymentProvider;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentRefundRepository extends JpaRepository<PaymentRefund, Long> {

    Optional<PaymentRefund> findByProviderAndProviderRefundId(PaymentProvider provider, String providerRefundId);
}
