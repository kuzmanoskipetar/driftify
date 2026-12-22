package com.driftify.review.service.impl;

import com.driftify.exception.DuplicateResourceException;
import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.ResourceNotFoundException;
import com.driftify.exception.UnauthorizedOperationException;
import com.driftify.rental.exception.RentalNotFoundException;
import com.driftify.rental.model.Rental;
import com.driftify.review.model.RenterReview;
import com.driftify.user.model.User;
import com.driftify.review.dto.RenterReviewRequestDTO;
import com.driftify.review.dto.RenterReviewResponseDTO;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.review.repository.RenterReviewRepository;
import com.driftify.review.service.RenterReviewService;
import com.driftify.user.service.UserValidationService;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public Page<RenterReviewResponseDTO> getReviewsByRenter(Long renterId, int page, int size) {
        userValidationService.verifyUserExists(renterId);

        Pageable pageable = createReviewHistoryPageable(page, size);

        return renterReviewRepository.findByRentalRenterId(renterId, pageable)
                .map(review -> modelMapper.map(review, RenterReviewResponseDTO.class));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RenterReviewResponseDTO> getReviewsWrittenByOwner(Long ownerId, int page, int size) {
        userValidationService.verifyUserExists(ownerId);

        Pageable pageable = createReviewHistoryPageable(page, size);

        return renterReviewRepository.findByReviewerId(ownerId, pageable)
                .map(review -> modelMapper.map(review, RenterReviewResponseDTO.class));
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

    private Pageable createReviewHistoryPageable(int page, int size) {
        Sort reviewHistoryOrder = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        return PageRequest.of(page, size, reviewHistoryOrder);
    }

    private Rental findRentalOrThrow(Long rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new RentalNotFoundException("Rental not found"));
    }
}
