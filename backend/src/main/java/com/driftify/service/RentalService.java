package com.driftify.service;

import com.driftify.model.dto.RentalRequestDTO;
import com.driftify.model.dto.RentalResponseDTO;

import java.util.List;

public interface RentalService {
    RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO);

    List<RentalResponseDTO> getUserRentals(Long userId);

    RentalResponseDTO getRentalById(Long userId, Long rentalId);
}
