package com.driftify.rental.service.impl;

import com.driftify.rental.model.Rental;
import com.driftify.rental.model.RentalStatusHistory;
import com.driftify.user.model.User;
import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.model.enumeration.RentalTransitionActorType;
import com.driftify.rental.repository.RentalStatusHistoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RentalStatusHistoryServiceTest {

    private static final LocalDateTime TRANSITION_TIME =
            LocalDateTime.of(2026, 11, 28, 18, 30);

    @Mock
    private RentalStatusHistoryRepository historyRepository;

    @Test
    void shouldRecordUserTransition() {
        Rental rental = Rental.builder()
                .id(100L)
                .build();

        User actorUser = User.builder()
                .id(12L)
                .build();

        RentalStatusHistoryService historyService = new RentalStatusHistoryService(historyRepository);

        historyService.recordUserTransition(
                rental,
                RentalStatus.APPROVED,
                RentalStatus.CANCELLED,
                actorUser,
                RentalCancellationReason.OTHER,
                "Family emergency",
                TRANSITION_TIME
        );

        ArgumentCaptor<RentalStatusHistory> historyCaptor =
                ArgumentCaptor.forClass(RentalStatusHistory.class);

        verify(historyRepository).save(historyCaptor.capture());

        RentalStatusHistory history = historyCaptor.getValue();

        assertAll(
                () -> assertSame(rental, history.getRental()),
                () -> assertEquals(RentalStatus.APPROVED, history.getOldStatus()),
                () -> assertEquals(RentalStatus.CANCELLED, history.getNewStatus()),
                () -> assertEquals(RentalTransitionActorType.USER, history.getActorType()),
                () -> assertSame(actorUser, history.getActorUser()),
                () -> assertEquals(RentalCancellationReason.OTHER, history.getCancellationReason()),
                () -> assertEquals("Family emergency", history.getCancellationDetails()),
                () -> assertEquals(TRANSITION_TIME, history.getTransitionedAt())
        );
    }

    @Test
    void shouldRecordSystemTransitionWithoutUserOrCancellationInformation() {
        Rental rental = Rental.builder()
                .id(100L)
                .build();

        RentalStatusHistoryService historyService = new RentalStatusHistoryService(historyRepository);

        historyService.recordSystemTransition(
                rental,
                RentalStatus.PENDING,
                RentalStatus.EXPIRED,
                TRANSITION_TIME
        );

        ArgumentCaptor<RentalStatusHistory> historyCaptor =
                ArgumentCaptor.forClass(RentalStatusHistory.class);

        verify(historyRepository).save(historyCaptor.capture());

        RentalStatusHistory history = historyCaptor.getValue();

        assertAll(
                () -> assertSame(rental, history.getRental()),
                () -> assertEquals(RentalStatus.PENDING, history.getOldStatus()),
                () -> assertEquals(RentalStatus.EXPIRED, history.getNewStatus()),
                () -> assertEquals(RentalTransitionActorType.SYSTEM, history.getActorType()),
                () -> assertNull(history.getActorUser()),
                () -> assertNull(history.getCancellationReason()),
                () -> assertNull(history.getCancellationDetails()),
                () -> assertEquals(TRANSITION_TIME, history.getTransitionedAt())
        );
    }
}
