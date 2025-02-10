package com.driftify.service;

import com.driftify.model.dto.CarRequestDTO;
import com.driftify.model.dto.CarResponseDTO;

public interface CarService {
    CarResponseDTO createCar(Long ownerId, CarRequestDTO carRequestDTO);

    void deleteCar(Long userId, Long carId);
}
