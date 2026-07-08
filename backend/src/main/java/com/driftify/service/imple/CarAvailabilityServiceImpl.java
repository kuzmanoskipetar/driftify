package com.driftify.service.imple;

import com.driftify.exception.DateUnavailableException;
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
    private final ModelMapper modelMapper;
    private final CarAvailabilityValidationService validationService;

    @Override
    public List<CarAvailabilityResponseDTO> blockCarDates(Long carId, Long userId, CarAvailabilityRequestDTO requestDTO) {
        Car car = carValidationService.getCarAndVerifyOwner(carId, userId);

        if (!validationService.isCarAvailable(carId, requestDTO.getStartDate(), requestDTO.getEndDate())) {
            throw new DateUnavailableException("Car is already unavailable in this date range");
        }

        List<CarAvailability> availabilities = createAvailabilityRecords(
                car,
                requestDTO.getStartDate(),
                requestDTO.getEndDate(),
                requestDTO.getReason()
        );

        return carAvailabilityRepository.saveAll(availabilities)
                .stream()
                .map(availability -> modelMapper.map(availability, CarAvailabilityResponseDTO.class))
                .collect(Collectors.toList());
    }

    @Override
    public void unblockCarDates(Long carId, Long userId, LocalDate startDate, LocalDate endDate) {
        carValidationService.getCarAndVerifyOwner(carId, userId);

        if (validationService.isCarAvailable(carId, startDate, endDate)) {
            throw new DateUnavailableException("Car is not unavailable in this date range");
        }

        carAvailabilityRepository.deleteByCarIdAndUnavailableDateBetween(carId, startDate, endDate);
    }

    @Override
    public void unblockCarDatesInternal(Long carId, LocalDate startDate, LocalDate endDate) {
        carAvailabilityRepository.deleteByCarIdAndUnavailableDateBetween(carId, startDate, endDate);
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
