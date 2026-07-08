package com.driftify.service.imple;

import com.driftify.model.Car;
import com.driftify.model.User;
import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarUpdateDTO;
import com.driftify.model.embedded.Address;
import com.driftify.repository.CarImageRepository;
import com.driftify.repository.CarRepository;
import com.driftify.service.CarService;
import com.driftify.service.CarValidationService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CarServiceImpl implements CarService {

    private final CarRepository carRepository;
    private final UserValidationService userValidationService;
    private final CarImageRepository carImageRepository;
    private final CarValidationService carValidationService;
    private final ModelMapper modelMapper;

    @Override
    public CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO) {
        User owner = userValidationService.getUserOrThrow(ownerId);

        return mapToResponseDTO(carRepository.saveAndFlush(buildCar(owner, carRequestDTO)));
    }

    @Override
    public void deleteCar(Long userId, Long carId) {
        Car car = carValidationService.getCarAndVerifyOwner(carId, userId);

        carRepository.delete(car);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CarResponseDTO> getAllCars(Pageable pageable) {
        return carRepository.findAll(pageable)
                .map(car -> modelMapper.map(car, CarResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public CarResponseDTO getCarById(Long carId) {
        Car car = carValidationService.getCarOrThrow(carId);

        return mapToResponseDTO(car);
    }

    @Override
    public CarResponseDTO updateCar(Long carId, Long userId, CarUpdateDTO updateDTO) {
        Car car = carValidationService.getCarAndVerifyOwner(carId, userId);
        updateCarFields(car, updateDTO);

        return mapToResponseDTO(carRepository.save(car));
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
                .fuelType(carRequestDTO.getFuelType())
                .transmission(carRequestDTO.getTransmission())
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
