package com.driftify.rental.service;

import com.driftify.rental.dto.RentalRequestDTO;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.dto.RentalStatusUpdateDTO;
import org.springframework.data.domain.Page;

public interface RentalService {
    RentalResponseDTO createRental(Long renterId, RentalRequestDTO rentalRequestDTO);

    Page<RentalResponseDTO> getUserRentals(Long renterId, int page, int size);

    Page<RentalResponseDTO> getOwnerRentals(Long ownerId, int page, int size);

    RentalResponseDTO getRentalById(Long userId, Long rentalId);

    RentalStatusResponseDTO updateRentalStatus(Long rentalId, Long userId, RentalStatusUpdateDTO updateDTO);
}
