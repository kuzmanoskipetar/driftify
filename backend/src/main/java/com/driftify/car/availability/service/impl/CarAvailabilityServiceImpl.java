package com.driftify.car.availability.service.impl;

import com.driftify.car.availability.exception.DateUnavailableException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.car.listing.model.Car;
import com.driftify.car.availability.model.CarAvailability;
import com.driftify.car.availability.dto.CarAvailabilityBlockResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityConflictPreviewResponseDTO;
import com.driftify.car.availability.dto.CarAvailabilityRequestDTO;
import com.driftify.car.availability.dto.CarAvailabilityResponseDTO;
import com.driftify.car.availability.dto.AvailabilityConflictRentalResponseDTO;
import com.driftify.car.availability.model.enumeration.UnavailabilityReason;
import com.driftify.car.availability.repository.CarAvailabilityRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.car.availability.service.CarAvailabilityService;
import com.driftify.car.availability.service.CarAvailabilityValidationService;
import com.driftify.car.listing.service.CarValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CarAvailabilityServiceImpl implements CarAvailabilityService {

    private final CarAvailabilityRepository carAvailabilityRepository;
    private final RentalRepository rentalRepository;
    private final CarValidationService carValidationService;
    private final CarAvailabilityValidationService validationService;
    private final ModelMapper modelMapper;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public CarAvailabilityConflictPreviewResponseDTO previewBlockConflicts(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO) {
        carValidationService.getActiveCarAndVerifyOwner(carId, userId);

        validateOwnerManagedReason(requestDTO.getReason());
        validateDatesCanBeBlocked(carId, requestDTO.getStartDate(), requestDTO.getEndDate());

        long affectedPendingRequestCount = rentalRepository.countPendingRentalsOverlappingPeriod(
                carId,
                requestDTO.getStartDate(),
                requestDTO.getEndDate()
        );

        return CarAvailabilityConflictPreviewResponseDTO.builder()
                .carId(carId)
                .startDate(requestDTO.getStartDate())
                .endDate(requestDTO.getEndDate())
                .affectedPendingRequestCount(affectedPendingRequestCount)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AvailabilityConflictRentalResponseDTO> getBlockConflictDetails(
            Long carId,
            Long userId,
            CarAvailabilityRequestDTO requestDTO,
            int page,
            int size
    ) {
        carValidationService.getActiveCarAndVerifyOwner(carId, userId);

        validateOwnerManagedReason(requestDTO.getReason());
        validateDatesCanBeBlocked(carId, requestDTO.getStartDate(), requestDTO.getEndDate());

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.ASC, "createdAt")
        );

        return rentalRepository.findPendingRentalsOverlappingPeriod(
                carId,
                requestDTO.getStartDate(),
                requestDTO.getEndDate(),
                pageable
        );
    }

    @Override
    public CarAvailabilityBlockResponseDTO blockCarDates(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO) {
        Car car = carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);

        validateOwnerManagedReason(requestDTO.getReason());

        List<CarAvailability> blockedDates = blockDates(
                car,
                requestDTO.getStartDate(),
                requestDTO.getEndDate(),
                requestDTO.getReason()
        );

        int affectedPendingRequestCount = closePendingRequestsForBlockedPeriod(
                carId,
                requestDTO.getStartDate(),
                requestDTO.getEndDate()
        );

        List<CarAvailabilityResponseDTO> blockedDateResponses = blockedDates.stream()
                .map(availability -> modelMapper.map(availability, CarAvailabilityResponseDTO.class))
                .toList();

        return CarAvailabilityBlockResponseDTO.builder()
                .blockedDates(blockedDateResponses)
                .affectedPendingRequestCount(affectedPendingRequestCount)
                .build();
    }

    @Override
    public void blockCarDatesForRental(Long carId, LocalDate startDate, LocalDate endDate) {
        Car car = carValidationService.getCarOrThrow(carId);

        blockDates(car, startDate, endDate, UnavailabilityReason.RENTED);
    }

    @Override
    public void unblockCarDates(Long carId, Long userId, LocalDate startDate, LocalDate endDate) {
        carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);

        validateDatesCanBeManuallyUnblocked(carId, startDate, endDate);

        carAvailabilityRepository.deleteUnavailableDatesForCarInPeriodExcludingReason(
                carId,
                startDate,
                endDate,
                UnavailabilityReason.RENTED
        );
    }

    @Override
    public void unblockCarDatesInternal(Long carId, LocalDate startDate, LocalDate endDate) {
        carAvailabilityRepository.deleteUnavailableDatesForCarInPeriodWithReason(
                carId,
                startDate,
                endDate,
                UnavailabilityReason.RENTED
        );
    }

    private int closePendingRequestsForBlockedPeriod(Long carId, LocalDate startDate, LocalDate endDate) {
        return rentalRepository.markPendingRentalsAsUnavailableForBlockedPeriod(
                carId,
                startDate,
                endDate,
                LocalDateTime.now(clock)
        );
    }

    private List<CarAvailability> blockDates(Car car, LocalDate startDate, LocalDate endDate, UnavailabilityReason reason) {
        validateDatesCanBeBlocked(car.getId(), startDate, endDate);

        List<CarAvailability> availabilities = createAvailabilityRecords(
                car,
                startDate,
                endDate,
                reason
        );

        return carAvailabilityRepository.saveAll(availabilities);
    }

    private void validateDatesCanBeBlocked(Long carId, LocalDate startDate, LocalDate endDate) {
        if (!validationService.isCarAvailable(carId, startDate, endDate)) {
            throw new DateUnavailableException("Car is already unavailable in this date range");
        }
    }

    private void validateOwnerManagedReason(UnavailabilityReason reason) {
        if (reason == UnavailabilityReason.RENTED) {
            throw new InvalidOperationException("RENTED availability can only be managed by the rental system");
        }
    }

    private void validateDatesCanBeManuallyUnblocked(Long carId, LocalDate startDate, LocalDate endDate) {
        boolean carAvailable = validationService.isCarAvailable(carId, startDate, endDate);

        boolean containsRentedDates = carAvailabilityRepository.existsUnavailableDateForCarInPeriodWithReason(
                carId,
                startDate,
                endDate,
                UnavailabilityReason.RENTED
        );

        if (containsRentedDates) {
            throw new InvalidOperationException("Dates reserved by a rental cannot be manually unblocked");
        }

        if (carAvailable) {
            throw new DateUnavailableException("Car is not unavailable in this date range");
        }
    }

    private List<CarAvailability> createAvailabilityRecords(
            Car car,
            LocalDate startDate,
            LocalDate endDate,
            UnavailabilityReason unavailabilityReason
    ) {

        List<CarAvailability> availabilities = new ArrayList<>();
        LocalDate currentDate = startDate;

        while (currentDate.isBefore(endDate)) {
            availabilities.add(CarAvailability.builder()
                    .car(car)
                    .unavailableDate(currentDate)
                    .reason(unavailabilityReason)
                    .build());
            currentDate = currentDate.plusDays(1);
        }

        return availabilities;
    }
}
