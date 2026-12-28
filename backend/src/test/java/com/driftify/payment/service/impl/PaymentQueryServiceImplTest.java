package com.driftify.payment.service.impl;

import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.car.listing.model.Car;
import com.driftify.payment.model.Payment;
import com.driftify.rental.model.Rental;
import com.driftify.user.model.User;
import com.driftify.payment.dto.PaymentStatusResponseDTO;
import com.driftify.payment.model.enumeration.PaymentCurrency;
import com.driftify.payment.model.enumeration.PaymentState;
import com.driftify.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentQueryServiceImplTest {

    private static final Long PAYMENT_ID = 50L;
    private static final Long RENTAL_ID = 100L;
    private static final Long RENTER_ID = 200L;
    private static final Long OWNER_ID = 300L;
    private static final Long UNRELATED_USER_ID = 400L;

    private static final LocalDateTime PAYMENT_DUE_AT = LocalDateTime.of(2026, 11, 4, 12, 0);
    private static final LocalDateTime PAYMENT_INITIATED_AT = LocalDateTime.of(2026, 11, 3, 13, 0);
    private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 11, 3, 13, 5);

    @Mock
    private PaymentRepository paymentRepository;

    private PaymentQueryServiceImpl paymentQueryService;

    @BeforeEach
    void setUp() {
        paymentQueryService = new PaymentQueryServiceImpl(paymentRepository);
    }

    @Test
    void shouldReturnPaymentStatusToRenter() {
        Payment payment = createPayment();

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        PaymentStatusResponseDTO response = paymentQueryService.getPaymentStatus(
                RENTAL_ID,
                RENTER_ID
        );

        assertResponse(response);

        verify(paymentRepository).findByRentalId(RENTAL_ID);
    }

    @Test
    void shouldReturnPaymentStatusToOwner() {
        Payment payment = createPayment();

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        PaymentStatusResponseDTO response = paymentQueryService.getPaymentStatus(
                RENTAL_ID,
                OWNER_ID
        );

        assertResponse(response);
    }

    @Test
    void shouldRejectPaymentViewByUnrelatedUser() {
        Payment payment = createPayment();

        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.of(payment));

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> paymentQueryService.getPaymentStatus(
                        RENTAL_ID,
                        UNRELATED_USER_ID
                )
        );

        assertEquals(
                "You are not authorized to view this payment",
                exception.getMessage()
        );
    }

    @Test
    void shouldRejectPaymentViewWhenPaymentDoesNotExist() {
        when(paymentRepository.findByRentalId(RENTAL_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentQueryService.getPaymentStatus(
                        RENTAL_ID,
                        RENTER_ID
                )
        );

        assertEquals("Payment not found for rental", exception.getMessage());
    }

    private Payment createPayment() {
        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        Car car = Car.builder()
                .owner(owner)
                .build();

        Rental rental = Rental.builder()
                .id(RENTAL_ID)
                .renter(renter)
                .car(car)
                .build();

        return Payment.builder()
                .id(PAYMENT_ID)
                .rental(rental)
                .status(PaymentState.SUCCEEDED)
                .currency(PaymentCurrency.EUR)
                .grossAmount(new BigDecimal("120.00"))
                .paymentDueAt(PAYMENT_DUE_AT)
                .paymentInitiatedAt(PAYMENT_INITIATED_AT)
                .paidAt(PAID_AT)
                .refundedAmount(BigDecimal.ZERO)
                .build();
    }

    private void assertResponse(PaymentStatusResponseDTO response) {
        assertAll(
                () -> assertEquals(PAYMENT_ID, response.getPaymentId()),
                () -> assertEquals(RENTAL_ID, response.getRentalId()),
                () -> assertEquals(PaymentState.SUCCEEDED, response.getStatus()),
                () -> assertEquals(new BigDecimal("120.00"), response.getAmount()),
                () -> assertEquals(PaymentCurrency.EUR, response.getCurrency()),
                () -> assertEquals(PAYMENT_DUE_AT, response.getPaymentDueAt()),
                () -> assertEquals(PAYMENT_INITIATED_AT, response.getPaymentInitiatedAt()),
                () -> assertEquals(PAID_AT, response.getPaidAt()),
                () -> assertNull(response.getCancelledAt()),
                () -> assertEquals(BigDecimal.ZERO, response.getRefundedAmount()),
                () -> assertNull(response.getRefundedAt())
        );
    }
}
