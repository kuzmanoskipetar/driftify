package com.driftify.service.imple;

import com.driftify.exception.CarNotFoundException;
import com.driftify.exception.InvalidEnumException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.exception.UserNotFoundException;
import com.driftify.model.Car;
import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.enumeration.FuelType;
import com.driftify.model.enumeration.Transmission;
import com.driftify.repository.CarRepository;
import com.driftify.repository.UserRepository;
import com.driftify.service.CarService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class CarServiceImpl implements CarService {

    private final CarRepository carRepository;
    private final UserRepository userRepository;
    private final ModelMapper modelMapper;

    public CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO) {
        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UserNotFoundException("Owner not found"));

        Transmission transmission;
        FuelType fuelType;
        try {
            transmission = Transmission.valueOf(carRequestDTO.getTransmission().toUpperCase());
            fuelType = FuelType.valueOf(carRequestDTO.getFuelType().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidEnumException("Invalid type for enum: " + carRequestDTO.getFuelType());
        }

        Car car = Car.builder()
                .owner(owner)
                .brand(carRequestDTO.getBrand())
                .model(carRequestDTO.getModel())
                .category(carRequestDTO.getCategory())
                .mileage(carRequestDTO.getMileage())
                .seatingCapacity(carRequestDTO.getSeatingCapacity())
                .firstRegistration(carRequestDTO.getFirstRegistration())
                .numberOfDoors(carRequestDTO.getNumberOfDoors())
                .fuelType(fuelType)
                .transmission(transmission)
                .fuelConsumption(carRequestDTO.getFuelConsumption())
                .dailyRate(carRequestDTO.getDailyRate())
                .description(carRequestDTO.getDescription())
                .availability(new ArrayList<>())
                .additionalFeatures(carRequestDTO.getAdditionalFeatures())
                .build();

        return modelMapper.map(carRepository.save(car), CarResponseDTO.class);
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

        return modelMapper.map(car, CarResponseDTO.class);
    }
}
