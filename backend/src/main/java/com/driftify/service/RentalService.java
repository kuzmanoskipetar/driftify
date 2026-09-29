package com.driftify.service;

import com.driftify.model.dto.RentalRequestDTO;
import com.driftify.model.dto.RentalResponseDTO;
import com.driftify.model.dto.RentalStatusResponseDTO;
import com.driftify.model.dto.RentalStatusUpdateDTO;
import org.springframework.data.domain.Page;

public interface RentalService {
    RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO);

    Page<RentalResponseDTO> getUserRentals(Long renterId, int page, int size);

    Page<RentalResponseDTO> getOwnerRentals(Long ownerId, int page, int size);

    RentalResponseDTO getRentalById(Long userId, Long rentalId);

    RentalStatusResponseDTO updateRentalStatus(Long rentalId, Long userId, RentalStatusUpdateDTO updateDTO);
}
