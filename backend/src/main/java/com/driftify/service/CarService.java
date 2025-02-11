package com.driftify.service;

import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.CarUpdateDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface CarService {
    CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO);

    void deleteCar(Long userId, Long carId);

    Page<CarResponseDTO> getAllCars(Pageable pageable);

    CarResponseDTO getCarById(Long carId);

    CarResponseDTO updateCar(Long carId, Long userId, CarUpdateDTO updateDTO);
}
