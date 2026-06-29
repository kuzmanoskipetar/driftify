package com.driftify.service.imple;

import com.driftify.exception.CarNotFoundException;
import com.driftify.exception.InvalidEnumException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.exception.UserNotFoundException;
import com.driftify.model.Car;
import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarUpdateDTO;
import com.driftify.model.embedded.Address;
import com.driftify.model.enumeration.FuelType;
import com.driftify.model.enumeration.Transmission;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.CarRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.CarService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Arrays;

@Service
@RequiredArgsConstructor
public class CarServiceImpl implements CarService {

    private final CarRepository carRepository;
    private final UserRepository userRepository;
    private final CarImageRepository carImageRepository;
    private final ModelMapper modelMapper;

    public CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UserNotFoundException("Owner not found"));

        validateEnums(carRequestDTO.getTransmission(), carRequestDTO.getFuelType());

        return mapToResponseDTO(carRepository.save(buildCar(owner, carRequestDTO)));
    }

    @Override
    public void deleteCar(Long userId, Long carId) {
        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car with ID: " + carId + " does not exist"));

        if (!car.getOwner().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not own this car, so you cannot delete it");
        }

        carRepository.delete(car);
    }

    @Override
    public Page<CarResponseDTO> getAllCars(Pageable pageable) {
        return carRepository.findAll(pageable)
                .map(car -> modelMapper.map(car, CarResponseDTO.class));
    }

    @Override
    public CarResponseDTO getCarById(Long carId) {

        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car with ID: " + carId + " does not exist"));

        return mapToResponseDTO(car);
    }

    @Override
    public CarResponseDTO updateCar(Long carId, Long userId, CarUpdateDTO updateDTO) {
        Car car = carRepository.findById(carId)
                .orElseThrow(() -> new CarNotFoundException("Car with ID: " + carId + " does not exist"));

        if (!car.getOwner().getId().equals(userId)) {
            throw new UnauthorizedOperationException("You do not own this car, so you cannot update it");
        }

        validateEnums(updateDTO.getTransmission(), updateDTO.getFuelType());
        updateCarFields(car, updateDTO);

        return mapToResponseDTO(carRepository.save(car));
    }

    private void validateEnums(String transmission, String fuelType) {
        try {
            if (transmission != null) {
                Transmission.valueOf(transmission.toUpperCase());
            }
            if (fuelType != null) {
                FuelType.valueOf(fuelType.toUpperCase());
            }
        } catch (IllegalArgumentException e) {
            throw new InvalidEnumException(
                    "Invalid enum value! Must be one of: \n" +
                            "Transmission: " + Arrays.toString(Transmission.values()) + "\n" +
                            "Fuel Type: " + Arrays.toString(FuelType.values())
            );
        }
    }

    private Car buildCar(User owner, CarRequestDTO carRequestDTO) {
        return Car.builder()
                .owner(owner)
                .brand(carRequestDTO.getBrand())
                .model(carRequestDTO.getModel())
                .category(carRequestDTO.getCategory())
                .mileage(carRequestDTO.getMileage())
                .seatingCapacity(carRequestDTO.getSeatingCapacity())
                .firstRegistration(carRequestDTO.getFirstRegistration())
                .numberOfDoors(carRequestDTO.getNumberOfDoors())
                .fuelType(FuelType.valueOf(carRequestDTO.getFuelType().toUpperCase()))
                .transmission(Transmission.valueOf(carRequestDTO.getTransmission().toUpperCase()))
                .fuelConsumption(carRequestDTO.getFuelConsumption())
                .dailyRate(carRequestDTO.getDailyRate())
                .description(carRequestDTO.getDescription())
                .additionalFeatures(carRequestDTO.getAdditionalFeatures())
                .location(modelMapper.map(carRequestDTO.getLocation(), Address.class))
                .build();
    }

    private CarResponseDTO mapToResponseDTO(Car car) {
        CarResponseDTO carResponseDTO = modelMapper.map(car, CarResponseDTO.class);

        carImageRepository.findByCarIdAndPrimaryImageTrue(car.getId())
                .ifPresent(image -> carResponseDTO.setPrimaryImageId(image.getId()));

        return carResponseDTO;
    }

    private void updateCarFields(Car car, CarUpdateDTO updateDTO) {
        if (updateDTO.getBrand() != null) {
            car.setBrand(updateDTO.getBrand());
        }
        if (updateDTO.getModel() != null) {
            car.setModel(updateDTO.getModel());
        }
        if (updateDTO.getCategory() != null) {
            car.setCategory(updateDTO.getCategory());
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
            car.setFuelType(FuelType.valueOf(updateDTO.getFuelType().toUpperCase()));
        }
        if (updateDTO.getTransmission() != null) {
            car.setTransmission(Transmission.valueOf(updateDTO.getTransmission().toUpperCase()));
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
