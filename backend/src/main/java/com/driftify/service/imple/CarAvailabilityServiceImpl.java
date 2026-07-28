package com.driftify.service.imple;

import com.driftify.exception.DateUnavailableException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.model.Car;
import com.driftify.model.CarAvailability;
import com.driftify.model.dto.CarAvailabilityRequestDTO;
import com.driftify.model.dto.CarAvailabilityResponseDTO;
import com.driftify.model.enumeration.UnavailabilityReason;
import com.driftify.repository.CarAvailabilityRepository;
import com.driftify.service.CarAvailabilityService;
import com.driftify.service.CarAvailabilityValidationService;
import com.driftify.service.CarValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CarAvailabilityServiceImpl implements CarAvailabilityService {

    private final CarAvailabilityRepository carAvailabilityRepository;
    private final CarValidationService carValidationService;
    private final CarAvailabilityValidationService validationService;
    private final ModelMapper modelMapper;

    @Override
    public List<CarAvailabilityResponseDTO> blockCarDates(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO) {
        Car car = carValidationService.getCarAndVerifyOwner(carId, userId);

        validateOwnerManagedReason(requestDTO.getReason());

        List<CarAvailability> availabilities = blockDates(
                car,
                requestDTO.getStartDate(),
                requestDTO.getEndDate(),
                requestDTO.getReason()
        );

        return availabilities.stream()
                .map(availability -> modelMapper.map(availability, CarAvailabilityResponseDTO.class))
                .collect(Collectors.toList());
    }

    @Override
    public void blockCarDatesForRental(Long carId, LocalDate startDate, LocalDate endDate) {
        Car car = carValidationService.getCarOrThrow(carId);

        blockDates(car, startDate, endDate, UnavailabilityReason.RENTED);
    }

    @Override
    public void unblockCarDates(Long carId, Long userId, LocalDate startDate, LocalDate endDate) {
        carValidationService.getCarAndVerifyOwner(carId, userId);

        validateDatesCanBeManuallyUnblocked(carId, startDate, endDate);

        carAvailabilityRepository.deleteByCarIdAndUnavailableDateBetweenAndReasonNot(
                carId,
                startDate,
                endDate,
                UnavailabilityReason.RENTED
        );
    }

    @Override
    public void unblockCarDatesInternal(Long carId, LocalDate startDate, LocalDate endDate) {
        carAvailabilityRepository.deleteByCarIdAndUnavailableDateBetweenAndReason(
                carId,
                startDate,
                endDate,
                UnavailabilityReason.RENTED
        );
    }

    private List<CarAvailability> blockDates(Car car, LocalDate startDate, LocalDate endDate, UnavailabilityReason reason) {
        if (!validationService.isCarAvailable(car.getId(), startDate, endDate)) {
            throw new DateUnavailableException("Car is already unavailable in this date range");
        }

        List<CarAvailability> availabilities = createAvailabilityRecords(
                car,
                startDate,
                endDate,
                reason
        );

        return carAvailabilityRepository.saveAll(availabilities);
    }

    private void validateOwnerManagedReason(UnavailabilityReason reason) {
        if (reason == UnavailabilityReason.RENTED) {
            throw new InvalidOperationException("RENTED availability can only be managed by the rental system");
        }
    }

    private void validateDatesCanBeManuallyUnblocked(Long carId, LocalDate startDate, LocalDate endDate) {
        validationService.isCarAvailable(carId, startDate, endDate);

        boolean containsRentedDates = carAvailabilityRepository.existsByCarIdAndUnavailableDateBetweenAndReason(
                carId,
                startDate,
                endDate,
                UnavailabilityReason.RENTED
        );

        if (containsRentedDates) {
            throw new InvalidOperationException("Dates reserved by a rental cannot be manually unblocked");
        }

        boolean containsUnavailableDates =
                carAvailabilityRepository.existsByCarIdAndUnavailableDateBetween(
                        carId,
                        startDate,
                        endDate
                );

        if (!containsUnavailableDates) {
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

        while (!currentDate.isAfter(endDate)) {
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
