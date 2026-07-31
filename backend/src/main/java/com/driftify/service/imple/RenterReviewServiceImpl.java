package com.driftify.service.imple;

import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.RentalNotFoundException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.model.Rental;
import com.driftify.model.RenterReview;
import com.driftify.model.User;
import com.driftify.model.dto.RenterReviewRequestDTO;
import com.driftify.model.dto.RenterReviewResponseDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.RenterReviewRepository;
import com.driftify.service.RenterReviewService;
import com.driftify.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class RenterReviewServiceImpl implements RenterReviewService {

    private final RenterReviewRepository renterReviewRepository;
    private final RentalRepository rentalRepository;
    private final UserValidationService userValidationService;
    private final ModelMapper modelMapper;

    @Override
    public RenterReviewResponseDTO createReview(Long ownerId, RenterReviewRequestDTO requestDTO) {
        User reviewer = userValidationService.getUserOrThrow(ownerId);

        Rental rental = findRentalOrThrow(requestDTO.getRentalId());

        validateReviewEligibility(rental, ownerId);

        RenterReview savedReview = renterReviewRepository.saveAndFlush(buildReview(reviewer, rental, requestDTO));

        return modelMapper.map(savedReview, RenterReviewResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RenterReviewResponseDTO> getReviewsByRenter(Long renterId) {
        userValidationService.verifyUserExists(renterId);

        return renterReviewRepository
                .findByRentalRenterId(renterId)
                .stream()
                .map(review -> modelMapper.map(review, RenterReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RenterReviewResponseDTO>
    getReviewsByRenterPaginated(Long renterId, int page, int size) {
        userValidationService.verifyUserExists(renterId);

        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());

        return renterReviewRepository
                .findByRentalRenterId(renterId, pageable)
                .map(review -> modelMapper.map(review, RenterReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RenterReviewResponseDTO> getReviewsWrittenByOwner(Long ownerId) {
        userValidationService.verifyUserExists(ownerId);

        return renterReviewRepository
                .findByReviewerId(ownerId)
                .stream()
                .map(review -> modelMapper.map(review, RenterReviewResponseDTO.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public RenterReviewResponseDTO getOwnerReviewForRental(Long rentalId, Long ownerId) {
        return renterReviewRepository
                .findByRentalIdAndReviewerId(rentalId, ownerId)
                .map(review -> modelMapper.map(review, RenterReviewResponseDTO.class))
                .orElseThrow(() -> new ResourceNotFoundException("Renter review not found for this rental"));
    }

    private void validateReviewEligibility(Rental rental, Long ownerId) {
        if (!rental.getCar().getOwner().getId().equals(ownerId)) {
            throw new UnauthorizedOperationException("Only the car owner can review the renter");
        }

        if (rental.getStatus() != RentalStatus.COMPLETED) {
            throw new InvalidOperationException("Renter reviews can only be created for completed rentals");
        }

        if (renterReviewRepository.existsByRentalId(rental.getId())) {
            throw new DuplicateResourceException("The renter has already been reviewed for this rental");
        }
    }

    private RenterReview buildReview(User reviewer, Rental rental, RenterReviewRequestDTO requestDTO) {
        return RenterReview.builder()
                .rental(rental)
                .reviewer(reviewer)
                .rating(requestDTO.getRating())
                .comment(requestDTO.getComment())
                .build();
    }

    private Rental findRentalOrThrow(Long rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));
    }
}