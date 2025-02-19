package com.driftify.service;

import com.driftify.model.dto.RentalRequestDTO;
import com.driftify.model.dto.RentalResponseDTO;
import com.driftify.model.dto.RentalStatusResponseDTO;
import com.driftify.model.dto.RentalStatusUpdateDTO;

import java.util.List;

public interface RentalService {
    RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO);

    List<RentalResponseDTO> getUserRentals(Long userId);

    List<RentalResponseDTO> getOwnerRentals(Long ownerId);

    RentalResponseDTO getRentalById(Long userId, Long rentalId);

    RentalStatusResponseDTO updateRentalStatus(Long rentalId, Long userId, RentalStatusUpdateDTO updateDTO);
}
