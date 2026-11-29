package com.driftify.service.imple;

import com.driftify.model.Rental;
import com.driftify.model.RentalStatusHistory;
import com.driftify.model.User;
import com.driftify.model.enumeration.RentalCancellationReason;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.model.enumeration.RentalTransitionActorType;
import com.driftify.repository.RentalStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class RentalStatusHistoryService {

    private final RentalStatusHistoryRepository historyRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordUserTransition(
            Rental rental,
            RentalStatus oldStatus,
            RentalStatus newStatus,
            User actorUser,
            RentalCancellationReason cancellationReason,
            String cancellationDetails,
            LocalDateTime transitionedAt
    ) {
        RentalStatusHistory history = RentalStatusHistory.builder()
                .rental(rental)
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .actorType(RentalTransitionActorType.USER)
                .actorUser(actorUser)
                .cancellationReason(cancellationReason)
                .cancellationDetails(cancellationDetails)
                .transitionedAt(transitionedAt)
                .build();

        historyRepository.save(history);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordSystemTransition(
            Rental rental,
            RentalStatus oldStatus,
            RentalStatus newStatus,
            LocalDateTime transitionedAt
    ) {
        RentalStatusHistory history = RentalStatusHistory.builder()
                .rental(rental)
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .actorType(RentalTransitionActorType.SYSTEM)
                .transitionedAt(transitionedAt)
                .build();

        historyRepository.save(history);
    }
}
