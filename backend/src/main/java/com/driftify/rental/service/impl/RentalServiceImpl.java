package com.driftify.rental.service.impl;

import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.availability.service.CarAvailabilityValidationService;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.exception.*;
import com.driftify.car.availability.exception.DateUnavailableException;
import com.driftify.car.listing.model.Car;
import com.driftify.rental.model.Rental;
import com.driftify.rental.exception.*;
import com.driftify.user.model.User;
import com.driftify.rental.dto.RentalRequestDTO;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.dto.RentalStatusUpdateDTO;
import com.driftify.rental.model.enumeration.RentalCancellationReason;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.rental.service.RentalService;
import com.driftify.payment.service.PaymentService;
import com.driftify.user.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class RentalServiceImpl implements RentalService {

    private static final LocalTime PICKUP_OPENING_TIME = LocalTime.of(14, 0);
    private static final LocalTime RETURN_DEADLINE_TIME = LocalTime.of(10, 0);

    private final RentalRepository rentalRepository;
    private final CarValidationService carValidationService;
    private final UserValidationService userValidationService;
    private final CarAvailabilityValidationService validationService;
    private final CarAvailabilityService availabilityService;
    private final PaymentService paymentService;
    private final RentalStatusHistoryService historyService;
    private final ModelMapper modelMapper;
    private final Clock clock;

    private static final Map<RentalStatus, Set<RentalStatus>> VALID_TRANSITIONS = Map.ofEntries(
            Map.entry(RentalStatus.PENDING, Set.of(
                    RentalStatus.APPROVED,
                    RentalStatus.REJECTED,
                    RentalStatus.CANCELLED
            )),
            Map.entry(RentalStatus.APPROVED, Set.of(RentalStatus.PICKED_UP, RentalStatus.CANCELLED)),
            Map.entry(RentalStatus.PICKED_UP, Set.of(RentalStatus.RETURNED)),
            Map.entry(RentalStatus.RETURNED, Set.of(RentalStatus.COMPLETED)),
            Map.entry(RentalStatus.REJECTED, Set.of()),
            Map.entry(RentalStatus.UNAVAILABLE, Set.of()),
            Map.entry(RentalStatus.EXPIRED, Set.of()),
            Map.entry(RentalStatus.COMPLETED, Set.of()),
            Map.entry(RentalStatus.CANCELLED, Set.of()),
            Map.entry(RentalStatus.NO_SHOW, Set.of()),
            Map.entry(RentalStatus.OWNER_NO_SHOW, Set.of())
    );

    @Override
    public RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO) {
        Car car = carValidationService.getActiveCarForUpdateOrThrow(rentalRequestDTO.getCarId());
        User renter = userValidationService.getUserOrThrow(renterId);

        validateRentalRequest(car, renter, rentalRequestDTO);

        Rental saved = rentalRepository.saveAndFlush(buildRental(car, renter, rentalRequestDTO));

        historyService.recordUserTransition(
                saved,
                null,
                RentalStatus.PENDING,
                renter,
                null,
                null,
                LocalDateTime.now(clock)
        );

        return modelMapper.map(saved, RentalResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RentalResponseDTO> getUserRentals(Long renterId, int page, int size) {
        userValidationService.verifyUserExists(renterId);

        Pageable pageable = createRentalHistoryPageable(page, size);

        return rentalRepository.findByRenterId(renterId, pageable)
                .map(rental -> modelMapper.map(rental, RentalResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RentalResponseDTO> getOwnerRentals(Long ownerId, int page, int size) {
        userValidationService.verifyUserExists(ownerId);

        Pageable pageable = createRentalHistoryPageable(page, size);

        return rentalRepository.findByCarOwnerId(ownerId, pageable)
                .map(rental -> modelMapper.map(rental, RentalResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public RentalResponseDTO getRentalById(Long userId, Long rentalId) {
        userValidationService.verifyUserExists(userId);

        Rental rental = findRentalOrThrow(rentalId);

        if ((!isUserRenter(rental, userId) && !isUserOwner(rental, userId))) {
            throw new UnauthorizedRentalAccessException("You are not authorized to view this rental");
        }

        return modelMapper.map(rental, RentalResponseDTO.class);
    }

    @Override
    public RentalStatusResponseDTO updateRentalStatus(Long rentalId, Long userId, RentalStatusUpdateDTO statusUpdateDTO) {
        User actorUser = userValidationService.getUserOrThrow(userId);

        RentalStatus newStatus = statusUpdateDTO.getStatus();
        String cancellationDetails = normalizeCancellationDetails(statusUpdateDTO.getCancellationDetails());

        validateTransitionMetadata(newStatus, statusUpdateDTO.getCancellationReason(), cancellationDetails);

        lockCarForRentalStatusUpdate(rentalId, newStatus);

        Rental rental = findRentalForStatusUpdateOrThrow(rentalId);
        RentalStatus currentStatus = rental.getStatus();

        validateUserAuthorization(rental, userId, currentStatus, newStatus);
        validateStatusTransition(currentStatus, newStatus);
        validateTransitionTiming(rental, newStatus);
        validatePaymentRequirement(rental, newStatus);

        Rental updatedRental = applyStatusUpdate(rental, newStatus);

        handleTransitionSideEffects(updatedRental, currentStatus, newStatus);

        historyService.recordUserTransition(
                updatedRental,
                currentStatus,
                newStatus,
                actorUser,
                statusUpdateDTO.getCancellationReason(),
                cancellationDetails,
                updatedRental.getStatusUpdatedAt()
        );

        RentalStatusResponseDTO responseDTO = modelMapper.map(updatedRental, RentalStatusResponseDTO.class);
        responseDTO.setOldStatus(currentStatus);

        return responseDTO;
    }

    private String normalizeCancellationDetails(String cancellationDetails) {
        if (cancellationDetails == null) {
            return null;
        }

        String normalizedDetails = cancellationDetails.strip();

        return normalizedDetails.isEmpty() ? null : normalizedDetails;
    }

    private void validateTransitionMetadata(
            RentalStatus newStatus,
            RentalCancellationReason cancellationReason,
            String cancellationDetails
    ) {
        if (newStatus == RentalStatus.CANCELLED) {
            if (cancellationReason == null) {
                throw new InvalidOperationException("Cancellation reason is required");
            }

            if (cancellationReason == RentalCancellationReason.OWNER_NO_SHOW) {
                throw new InvalidOperationException("OWNER_NO_SHOW is reserved for administrative report resolution");
            }

            return;
        }

        if (cancellationReason != null || cancellationDetails != null) {
            throw new InvalidOperationException("Cancellation information is allowed only when cancelling a rental");
        }
    }

    private void lockCarForRentalStatusUpdate(Long rentalId, RentalStatus newStatus) {
        if (newStatus != RentalStatus.APPROVED && newStatus != RentalStatus.CANCELLED) {
            return;
        }

        Long carId = rentalRepository.findCarIdByRentalId(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));

        if (newStatus == RentalStatus.APPROVED) {
            carValidationService.getActiveCarForUpdateOrThrow(carId);
            return;
        }

        carValidationService.getCarForUpdateOrThrow(carId);
    }

    private Rental findRentalForStatusUpdateOrThrow(Long rentalId) {
        return rentalRepository
                .findByIdForStatusUpdate(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));
    }

    private void validateUserAuthorization(
            Rental rental,
            Long userId,
            RentalStatus currentStatus,
            RentalStatus newStatus
    ) {
        if (newStatus == RentalStatus.CANCELLED) {
            validateCancellationAuthorization(rental, userId, currentStatus);
            return;
        }

        validateOwnerAuthorization(rental, userId);
    }

    private void validateCancellationAuthorization(Rental rental, Long userId, RentalStatus currentStatus) {
        if (isUserRenter(rental, userId)) {
            validateRenterCancellationDeadline(rental, currentStatus);
            return;
        }

        boolean ownerCancellingApprovedRental = isUserOwner(rental, userId) && currentStatus == RentalStatus.APPROVED;

        if (!ownerCancellingApprovedRental) {
            throw new UnauthorizedRentalAccessException("You are not authorized to cancel this rental");
        }
    }

    private void validateOwnerAuthorization(Rental rental, Long userId) {
        if (!isUserOwner(rental, userId)) {
            throw new UnauthorizedRentalAccessException("Only the car owner can update rental status");
        }
    }

    private void validateRenterCancellationDeadline(Rental rental, RentalStatus currentStatus) {
        if (currentStatus != RentalStatus.APPROVED) {
            return;
        }

        LocalDate firstNonCancellableDate = rental.getStartDate().minusDays(1);

        if (!LocalDate.now(clock).isBefore(firstNonCancellableDate)) {
            throw new InvalidOperationException("Approved rentals cannot be cancelled on the day before pickup or later");
        }
    }

    private void validateTransitionTiming(Rental rental, RentalStatus newStatus) {
        LocalDateTime now = LocalDateTime.now(clock);

        if (newStatus == RentalStatus.APPROVED) {
            validateApprovalDate(rental, now.toLocalDate());
        }

        if (newStatus == RentalStatus.PICKED_UP) {
            validatePickupTime(rental, now);
        }
    }

    private void validatePaymentRequirement(Rental rental, RentalStatus newStatus) {
        if (newStatus == RentalStatus.PICKED_UP) {
            paymentService.verifyRentalIsPaid(rental.getId());
        }
    }

    private void validateApprovalDate(Rental rental, LocalDate today) {
        if (today.isAfter(rental.getStartDate())) {
            throw new InvalidOperationException("The rental cannot be approved after the pickup date");
        }
    }

    private void validatePickupTime(Rental rental, LocalDateTime now) {
        if (now.isBefore(rental.getScheduledPickupAt())) {
            throw new InvalidOperationException("The rental cannot be marked as picked up before the scheduled pickup time");
        }

        if (!now.isBefore(rental.getScheduledReturnAt())) {
            throw new InvalidOperationException("The rental cannot be marked as picked up on or after the scheduled return time");
        }
    }

    private void validateStatusTransition(RentalStatus currentStatus, RentalStatus newStatus) {
        if (currentStatus == newStatus) {
            throw new InvalidStatusUpdateException("New status must be different from current status");
        }

        Set<RentalStatus> allowed = VALID_TRANSITIONS.getOrDefault(currentStatus, Set.of());

        if (!allowed.contains(newStatus)) {
            throw new InvalidStatusUpdateException(
                    "Cannot transition from " + currentStatus + " to " + newStatus +
                            ". Allowed transitions: " + allowed
            );
        }
    }

    private Pageable createRentalHistoryPageable(int page, int size) {
        Sort rentalHistoryOrder = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        return PageRequest.of(page, size, rentalHistoryOrder);
    }

    private Rental applyStatusUpdate(Rental rental, RentalStatus newStatus) {
        LocalDateTime transitionTime = LocalDateTime.now(clock);

        rental.setStatus(newStatus);
        rental.setStatusUpdatedAt(transitionTime);

        setTransitionTimestamp(rental, newStatus, transitionTime);

        return rentalRepository.save(rental);
    }

    private void setTransitionTimestamp(Rental rental, RentalStatus newStatus, LocalDateTime transitionTime) {
        switch (newStatus) {
            case PICKED_UP -> rental.setPickedUpAt(transitionTime);
            case RETURNED -> rental.setReturnedAt(transitionTime);
            case COMPLETED -> rental.setCompletedAt(transitionTime);
            default -> {
            }
        }
    }

    private Rental findRentalOrThrow(Long rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));
    }

    private boolean isUserOwner(Rental rental, Long userId) {
        return rental.getCar().getOwner().getId().equals(userId);
    }

    private boolean isUserRenter(Rental rental, Long userId) {
        return rental.getRenter().getId().equals(userId);
    }

    private void handleTransitionSideEffects(Rental rental, RentalStatus currentStatus, RentalStatus newStatus) {
        if (newStatus == RentalStatus.APPROVED) {
            completeRentalApproval(rental);
            return;
        }

        if (currentStatus == RentalStatus.APPROVED && newStatus == RentalStatus.CANCELLED) {
            cancelApprovedRental(rental);
        }
    }

    private void completeRentalApproval(Rental rental) {
        approveRentalDates(rental);
        paymentService.createPaymentForApprovedRental(rental);
    }

    private void cancelApprovedRental(Rental rental) {
        paymentService.handlePaymentForRentalCancellation(rental.getId(), rental.getStatusUpdatedAt());
        releaseApprovedRentalDates(rental);
    }

    private void approveRentalDates(Rental rental) {
        availabilityService.blockCarDatesForRental(rental.getCar().getId(), rental.getStartDate(), rental.getEndDate());

        rentalRepository.markOverlappingPendingRentalsAsUnavailable(
                rental.getCar().getId(),
                rental.getId(),
                rental.getStartDate(),
                rental.getEndDate(),
                rental.getStatusUpdatedAt()
        );
    }

    private void releaseApprovedRentalDates(Rental rental) {
        availabilityService.unblockCarDatesInternal(
                rental.getCar().getId(),
                rental.getStartDate(),
                rental.getEndDate()
        );
    }

    private void validateRentalRequest(Car car, User renter, RentalRequestDTO rentalRequestDTO) {
        if (car.getOwner().getId().equals(renter.getId())) {
            throw new SelfRentalNotAllowedException("You cannot rent your own car");
        }

        validateRentalPeriod(rentalRequestDTO);

        if (!validationService.isCarAvailable(car.getId(), rentalRequestDTO.getStartDate(), rentalRequestDTO.getEndDate())) {
            throw new DateUnavailableException("Car is not available for the requested period");
        }
    }

    private void validateRentalPeriod(RentalRequestDTO rentalRequest) {
        if (!rentalRequest.getStartDate().isBefore(rentalRequest.getEndDate())) {
            throw new InvalidRentalPeriodException("End date must be after start date");
        }
    }

    private Rental buildRental(Car car, User renter, RentalRequestDTO rentalRequestDTO) {
        long totalDays = ChronoUnit.DAYS.between(rentalRequestDTO.getStartDate(), rentalRequestDTO.getEndDate());
        return Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(rentalRequestDTO.getStartDate())
                .endDate(rentalRequestDTO.getEndDate())
                .scheduledPickupAt(rentalRequestDTO.getStartDate().atTime(PICKUP_OPENING_TIME))
                .scheduledReturnAt(rentalRequestDTO.getEndDate().atTime(RETURN_DEADLINE_TIME))
                .dailyRate(car.getDailyRate())
                .totalDays(totalDays)
                .totalPrice(car.getDailyRate().multiply(BigDecimal.valueOf(totalDays)))
                .build();
    }
}
