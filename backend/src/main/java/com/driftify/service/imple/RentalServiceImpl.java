package com.driftify.service.imple;

import com.driftify.exception.*;
import com.driftify.model.Car;
import com.driftify.model.Rental;
import com.driftify.model.User;
import com.driftify.model.dto.*;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.model.enumeration.UnavailabilityReason;
import com.driftify.repository.CarRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.CarAvailabilityService;
import com.driftify.service.CarAvailabilityValidationService;
import com.driftify.service.RentalService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class RentalServiceImpl implements RentalService {

    private final RentalRepository rentalRepository;
    private final CarRepository carRepository;
    private final UserRepository userRepository;
    private final CarAvailabilityValidationService validationService;
    private final CarAvailabilityService availabilityService;
    private final ModelMapper modelMapper;

    private static final Map<RentalStatus, Set<RentalStatus>> VALID_TRANSITIONS = Map.of(
            RentalStatus.PENDING, Set.of(RentalStatus.APPROVED, RentalStatus.REJECTED),
            RentalStatus.APPROVED, Set.of(RentalStatus.PICKED_UP, RentalStatus.CANCELLED),
            RentalStatus.PICKED_UP, Set.of(RentalStatus.IN_PROGRESS),
            RentalStatus.IN_PROGRESS, Set.of(RentalStatus.RETURNED),
            RentalStatus.RETURNED, Set.of(RentalStatus.COMPLETED),
            RentalStatus.REJECTED, Set.of(),
            RentalStatus.COMPLETED, Set.of(),
            RentalStatus.CANCELLED, Set.of()
    );

    @Override
    public RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO) {
        Car car = getCarOrThrow(rentalRequestDTO.getCarId());
        User renter = getUserOrThrow(renterId);

        validateRentalRequest(car, renter, rentalRequestDTO);

        Rental saved = rentalRepository.save(buildRental(car, renter, rentalRequestDTO));
        blockDatesForRental(car, rentalRequestDTO);

        return modelMapper.map(saved, RentalResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentalResponseDTO> getUserRentals(Long ownerId) {
        verifyUserExists(ownerId);

        return rentalRepository.findByRenterId(ownerId)
                .stream()
                .map(rental -> modelMapper.map(rental, RentalResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RentalResponseDTO> getOwnerRentals(Long ownerId) {
        verifyUserExists(ownerId);

        return rentalRepository.findByCarOwnerId(ownerId)
                .stream()
                .map(rental -> modelMapper.map(rental, RentalResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RentalResponseDTO getRentalById(Long userId, Long rentalId) {
        verifyUserExists(userId);

        Rental rental = findRentalOrThrow(rentalId);

        if ((!isUserRenter(rental, userId) && !isUserOwner(rental, userId))) {
            throw new UnauthorizedRentalAccessException("You are not authorized to view this rental");
        }

        return modelMapper.map(rental, RentalResponseDTO.class);
    }

    @Override
    public RentalStatusResponseDTO updateRentalStatus(Long rentalId, Long userId, RentalStatusUpdateDTO statusUpdateDTO) {
        verifyUserExists(userId);

        Rental rental = findRentalOrThrow(rentalId);

        RentalStatus newStatus = statusUpdateDTO.getStatus();
        RentalStatus currentStatus = rental.getStatus();

        validateUserAuthorization(rental, userId, newStatus);
        validateStatusTransition(currentStatus, newStatus);

        Rental updatedRental = applyStatusUpdate(rental, newStatus);

        releaseBlockedDatesIfCancelledOrRejected(rental, newStatus);

        RentalStatusResponseDTO responseDTO = modelMapper.map(updatedRental, RentalStatusResponseDTO.class);
        responseDTO.setOldStatus(currentStatus);

        return responseDTO;
    }

    private void validateUserAuthorization(Rental rental, Long userId, RentalStatus newStatus) {
        if (newStatus == RentalStatus.CANCELLED) {
            if (!isUserOwner(rental, userId) && !isUserRenter(rental, userId)) {
                throw new UnauthorizedRentalAccessException("You are not authorized to cancel this rental");
            }
        } else if (!isUserOwner(rental, userId)) {
            throw new UnauthorizedRentalAccessException("Only the car owner can update rental status");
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

    private Rental applyStatusUpdate(Rental rental, RentalStatus newStatus) {
        rental.setStatus(newStatus);
        rental.setStatusUpdatedAt(LocalDateTime.now());
        return rentalRepository.save(rental);
    }

    private void verifyUserExists(Long userId) {
        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException("User not found");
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

    private void releaseBlockedDatesIfCancelledOrRejected(Rental rental, RentalStatus newStatus) {
        if (newStatus == RentalStatus.CANCELLED || newStatus == RentalStatus.REJECTED) {
            availabilityService.unblockCarDatesInternal(
                    rental.getCar().getId(),
                    rental.getStartDate(),
                    rental.getEndDate()
            );
        }
    }

    private void validateRentalRequest(Car car, User renter, RentalRequestDTO rentalRequestDTO) {
        if (car.getOwner().getId().equals(renter.getId())) {
            throw new SelfRentalNotAllowedException("You cannot rent your own car");
        }
        if (rentalRequestDTO.getStartDate().equals(rentalRequestDTO.getEndDate())) {
            throw new InvalidRentalPeriodException("Rental period must be at least one day");
        }
        if (!validationService.isCarAvailable(car.getId(), rentalRequestDTO.getStartDate(), rentalRequestDTO.getEndDate())) {
            throw new DateUnavailableException("Car is not available for the requested period");
        }
    }

    private Rental buildRental(Car car, User renter, RentalRequestDTO rentalRequestDTO) {
        long totalDays = ChronoUnit.DAYS.between(rentalRequestDTO.getStartDate(), rentalRequestDTO.getEndDate()) + 1;
        return Rental.builder()
                .car(car)
                .renter(renter)
                .startDate(rentalRequestDTO.getStartDate())
                .endDate(rentalRequestDTO.getEndDate())
                .dailyRate(car.getDailyRate())
                .totalDays(totalDays)
                .totalPrice(car.getDailyRate().multiply(BigDecimal.valueOf(totalDays)))
                .build();
    }

    private void blockDatesForRental(Car car, RentalRequestDTO rentalRequestDTO) {
        CarAvailabilityRequestDTO availabilityRequest = CarAvailabilityRequestDTO.builder()
                .startDate(rentalRequestDTO.getStartDate())
                .endDate(rentalRequestDTO.getEndDate())
                .reason(UnavailabilityReason.RENTED)
                .build();
        availabilityService.blockCarDates(car.getId(), car.getOwner().getId(), availabilityRequest);
    }

    private Car getCarOrThrow(Long carId) {
        return carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car with ID: " + carId + " does not exist"));
    }

    private User getUserOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User not found"));
    }
}