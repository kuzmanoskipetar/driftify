package com.driftify.car.listing.service;

import com.driftify.car.listing.dto.CarRequestDTO;
import com.driftify.car.listing.dto.CarResponseDTO;
import com.driftify.car.listing.dto.CarUpdateDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CarService {
    CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO);

    void deleteCar(Long userId, Long carId);

    Page<CarResponseDTO> getAllCars(Pageable pageable);

    CarResponseDTO getCarById(Long carId);

    CarResponseDTO updateCar(Long carId, Long userId, CarUpdateDTO updateDTO);
}
