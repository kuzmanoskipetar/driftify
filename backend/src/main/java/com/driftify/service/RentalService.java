package com.driftify.service;

import com.driftify.model.dto.RentalRequestDTO;
import com.driftify.model.dto.RentalResponseDTO;

public interface RentalService {
    RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO);
}
