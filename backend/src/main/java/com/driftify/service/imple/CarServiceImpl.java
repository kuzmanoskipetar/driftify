package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.mapper.CarResponseMapper;
import com.driftify.model.Car;
import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarUpdateDTO;
import com.driftify.model.embedded.Address;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.service.CarService;
import com.driftify.service.CarValidationService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
@Transactional
public class CarServiceImpl implements CarService {

    private final CarRepository carRepository;
    private final RentalRepository rentalRepository;
    private final UserValidationService userValidationService;
    private final CarValidationService carValidationService;
    private final ModelMapper modelMapper;
    private final CarResponseMapper carResponseMapper;
    private final Clock clock;

    @Override
    public CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO) {
        User owner = userValidationService.getUserOrThrow(ownerId);

        Car savedCar = carRepository.saveAndFlush(buildCar(owner, carRequestDTO));

        return carResponseMapper.toResponse(savedCar);
    }

    @Override
    public void deleteCar(Long userId, Long carId) {
        Car car = carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);

        LocalDateTime deletedAt = LocalDateTime.now(clock);

        car.setDeletedAt(deletedAt);

        rentalRepository.markPendingRentalsAsUnavailableForDeactivatedCar(
                carId,
                RentalStatus.PENDING,
                RentalStatus.UNAVAILABLE,
                deletedAt
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CarResponseDTO> getAllCars(Pageable pageable) {
        Page<Car> cars = carRepository.findByDeletedAtIsNull(pageable);

        return carResponseMapper.toResponse(cars);
    }

    @Override
    @Transactional(readOnly = true)
    public CarResponseDTO getCarById(Long carId) {
        Car car = carValidationService.getCarOrThrow(carId);

        return carResponseMapper.toResponse(car);
    }

    @Override
    public CarResponseDTO updateCar(Long carId, Long userId, CarUpdateDTO updateDTO) {
        validateCarUpdateRequest(updateDTO);

        Car car = carValidationService.getActiveCarForUpdateAndVerifyOwner(carId, userId);
        updateCarFields(car, updateDTO);

        Car savedCar = carRepository.save(car);

        return carResponseMapper.toResponse(savedCar);
    }

    private void validateCarUpdateRequest(CarUpdateDTO updateDTO) {
        boolean noFieldsProvided = Stream.of(
                updateDTO.getBrand(),
                updateDTO.getModel(),
                updateDTO.getCategory(),
                updateDTO.getMileage(),
                updateDTO.getSeatingCapacity(),
                updateDTO.getNumberOfDoors(),
                updateDTO.getFuelType(),
                updateDTO.getTransmission(),
                updateDTO.getFuelConsumption(),
                updateDTO.getDailyRate(),
                updateDTO.getDescription(),
                updateDTO.getAdditionalFeatures(),
                updateDTO.getLocation()
        ).allMatch(Objects::isNull);

        if (noFieldsProvided) {
            throw new InvalidOperationException("At least one car field must be provided");
        }
    }

    private Car buildCar(User owner, CarRequestDTO carRequestDTO) {
        return Car.builder()
                .owner(owner)
                .brand(carRequestDTO.getBrand().strip())
                .model(carRequestDTO.getModel().strip())
                .category(carRequestDTO.getCategory().strip())
                .mileage(carRequestDTO.getMileage())
                .seatingCapacity(carRequestDTO.getSeatingCapacity())
                .firstRegistration(carRequestDTO.getFirstRegistration())
                .numberOfDoors(carRequestDTO.getNumberOfDoors())
                .fuelType(carRequestDTO.getFuelType())
                .transmission(carRequestDTO.getTransmission())
                .fuelConsumption(carRequestDTO.getFuelConsumption())
                .dailyRate(carRequestDTO.getDailyRate())
                .description(carRequestDTO.getDescription())
                .additionalFeatures(carRequestDTO.getAdditionalFeatures())
                .location(modelMapper.map(carRequestDTO.getLocation(), Address.class))
                .build();
    }

    private void updateCarFields(Car car, CarUpdateDTO updateDTO) {
        if (updateDTO.getBrand() != null) {
            car.setBrand(updateDTO.getBrand().strip());
        }
        if (updateDTO.getModel() != null) {
            car.setModel(updateDTO.getModel().strip());
        }
        if (updateDTO.getCategory() != null) {
            car.setCategory(updateDTO.getCategory().strip());
        }
        if (updateDTO.getMileage() != null) {
            car.setMileage(updateDTO.getMileage());
        }
        if (updateDTO.getSeatingCapacity() != null) {
            car.setSeatingCapacity(updateDTO.getSeatingCapacity());
        }
        if (updateDTO.getNumberOfDoors() != null) {
            car.setNumberOfDoors(updateDTO.getNumberOfDoors());
        }
        if (updateDTO.getFuelType() != null) {
            car.setFuelType(updateDTO.getFuelType());
        }
        if (updateDTO.getTransmission() != null) {
            car.setTransmission(updateDTO.getTransmission());
        }
        if (updateDTO.getFuelConsumption() != null) {
            car.setFuelConsumption(updateDTO.getFuelConsumption());
        }
        if (updateDTO.getDailyRate() != null) {
            car.setDailyRate(updateDTO.getDailyRate());
        }
        if (updateDTO.getDescription() != null) {
            car.setDescription(updateDTO.getDescription());
        }
        if (updateDTO.getAdditionalFeatures() != null) {
            car.setAdditionalFeatures(updateDTO.getAdditionalFeatures());
        }
        if (updateDTO.getLocation() != null) {
            car.setLocation(modelMapper.map(updateDTO.getLocation(), Address.class));
        }
    }
}
