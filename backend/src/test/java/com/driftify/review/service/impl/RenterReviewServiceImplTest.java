package com.driftify.review.service.impl;

import com.driftify.exception.*;
import com.driftify.car.listing.model.Car;
import com.driftify.rental.model.Rental;
import com.driftify.rental.exception.RentalNotFoundException;
import com.driftify.review.model.RenterReview;
import com.driftify.user.model.User;
import com.driftify.review.dto.RenterReviewRequestDTO;
import com.driftify.review.dto.RenterReviewResponseDTO;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.review.repository.RenterReviewRepository;
import com.driftify.user.service.UserValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.*;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RenterReviewServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long RENTER_ID = 2L;
    private static final Long CAR_ID = 10L;
    private static final Long RENTAL_ID = 100L;

    @Mock
    private RenterReviewRepository renterReviewRepository;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private ModelMapper modelMapper;

    private RenterReviewServiceImpl renterReviewService;

    @BeforeEach
    void setUp() {
        renterReviewService = new RenterReviewServiceImpl(
                renterReviewRepository,
                rentalRepository,
                userValidationService,
                modelMapper
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "Responsible renter.")
    void shouldAllowOwnerToCreateRenterReviewWithOptionalComment(String comment) {
        Rental rental = createRental(RentalStatus.COMPLETED);
        User reviewer = prepareReviewLookup(rental, OWNER_ID);
        RenterReviewRequestDTO request = reviewRequest();
        request.setComment(comment);

        RenterReviewResponseDTO expectedResponse = RenterReviewResponseDTO.builder()
                .rentalId(RENTAL_ID)
                .rating(request.getRating())
                .comment(comment)
                .build();

        when(renterReviewRepository.existsByRentalId(RENTAL_ID))
                .thenReturn(false);

        when(renterReviewRepository.saveAndFlush(any(RenterReview.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(modelMapper.map(any(RenterReview.class), eq(RenterReviewResponseDTO.class)))
                .thenReturn(expectedResponse);

        RenterReviewResponseDTO actualResponse = renterReviewService.createReview(OWNER_ID, request);

        ArgumentCaptor<RenterReview> reviewCaptor = ArgumentCaptor.forClass(RenterReview.class);

        verify(renterReviewRepository).saveAndFlush(reviewCaptor.capture());

        RenterReview savedReview = reviewCaptor.getValue();

        assertAll(
                () -> assertSame(rental, savedReview.getRental()),
                () -> assertSame(reviewer, savedReview.getReviewer()),
                () -> assertEquals(request.getRating(), savedReview.getRating()),
                () -> assertEquals(comment, savedReview.getComment()),
                () -> assertSame(expectedResponse, actualResponse)
        );
    }

    @ParameterizedTest
    @ValueSource(longs = {2L, 3L})
    void shouldRejectRenterReviewByUserWhoIsNotTheOwner(long userId) {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, userId);

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> renterReviewService.createReview(userId, reviewRequest())
        );

        assertEquals("Only the car owner can review the renter", exception.getMessage());

        verifyNoInteractions(renterReviewRepository, modelMapper);
    }

    @ParameterizedTest
    @EnumSource(
            value = RentalStatus.class,
            names = "COMPLETED",
            mode = EnumSource.Mode.EXCLUDE
    )
    void shouldRejectRenterReviewWhenRentalIsNotCompleted(RentalStatus rentalStatus) {
        Rental rental = createRental(rentalStatus);
        prepareReviewLookup(rental, OWNER_ID);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> renterReviewService.createReview(OWNER_ID, reviewRequest())
        );

        assertEquals("Renter reviews can only be created for completed rentals", exception.getMessage());

        verifyNoInteractions(renterReviewRepository, modelMapper);
    }

    @Test
    void shouldRejectDuplicateRenterReviewForSameRental() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, OWNER_ID);

        when(renterReviewRepository.existsByRentalId(RENTAL_ID))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> renterReviewService.createReview(OWNER_ID, reviewRequest())
        );

        assertEquals("The renter has already been reviewed for this rental", exception.getMessage());

        verify(renterReviewRepository, never()).saveAndFlush(any(RenterReview.class));

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectRenterReviewWhenRentalDoesNotExist() {
        User reviewer = User.builder()
                .id(OWNER_ID)
                .build();

        when(userValidationService.getUserOrThrow(OWNER_ID))
                .thenReturn(reviewer);

        when(rentalRepository.findById(RENTAL_ID))
                .thenReturn(Optional.empty());

        RentalNotFoundException exception = assertThrows(
                RentalNotFoundException.class,
                () -> renterReviewService.createReview(OWNER_ID, reviewRequest())
        );

        assertEquals("Rental not found", exception.getMessage());

        verifyNoInteractions(renterReviewRepository, modelMapper);
    }

    @Test
    void shouldMapRenterReviewPageAndPreservePaginationMetadata() {
        RenterReview firstReview = createReview(201L, 101L);
        RenterReview secondReview = createReview(202L, 102L);

        RenterReviewResponseDTO firstResponse = RenterReviewResponseDTO.builder()
                .id(201L)
                .build();

        RenterReviewResponseDTO secondResponse = RenterReviewResponseDTO.builder()
                .id(202L)
                .build();

        Page<RenterReview> repositoryPage = new PageImpl<>(
                List.of(firstReview, secondReview),
                PageRequest.of(1, 2),
                5
        );

        when(renterReviewRepository.findByRentalRenterId(eq(RENTER_ID), any(Pageable.class)))
                .thenReturn(repositoryPage);

        when(modelMapper.map(firstReview, RenterReviewResponseDTO.class))
                .thenReturn(firstResponse);

        when(modelMapper.map(secondReview, RenterReviewResponseDTO.class))
                .thenReturn(secondResponse);

        Page<RenterReviewResponseDTO> responsePage = renterReviewService.getReviewsByRenter(RENTER_ID, 1, 2);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(renterReviewRepository).findByRentalRenterId(eq(RENTER_ID), pageableCaptor.capture());

        Pageable requestedPage = pageableCaptor.getValue();

        Sort expectedSort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        assertAll(
                () -> assertEquals(1, requestedPage.getPageNumber()),
                () -> assertEquals(2, requestedPage.getPageSize()),
                () -> assertEquals(expectedSort, requestedPage.getSort()),
                () -> assertEquals(1, responsePage.getNumber()),
                () -> assertEquals(2, responsePage.getSize()),
                () -> assertEquals(5L, responsePage.getTotalElements()),
                () -> assertEquals(3, responsePage.getTotalPages()),
                () -> assertEquals(2, responsePage.getNumberOfElements()),
                () -> assertSame(firstResponse, responsePage.getContent().get(0)),
                () -> assertSame(secondResponse, responsePage.getContent().get(1))
        );

        verify(userValidationService).verifyUserExists(RENTER_ID);
    }

    @Test
    void shouldReturnPaginatedRenterReviewsWrittenByRequestedOwner() {
        RenterReview review = createReview(201L, RENTAL_ID);

        RenterReviewResponseDTO expectedResponse = RenterReviewResponseDTO.builder()
                .id(201L)
                .build();

        Page<RenterReview> repositoryPage = new PageImpl<>(
                List.of(review),
                PageRequest.of(0, 10),
                1
        );

        when(renterReviewRepository.findByReviewerId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(repositoryPage);

        when(modelMapper.map(review, RenterReviewResponseDTO.class))
                .thenReturn(expectedResponse);

        Page<RenterReviewResponseDTO> responses = renterReviewService.getReviewsWrittenByOwner(
                OWNER_ID,
                0,
                10
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(userValidationService).verifyUserExists(OWNER_ID);
        verify(renterReviewRepository).findByReviewerId(
                eq(OWNER_ID),
                pageableCaptor.capture()
        );

        Pageable capturedPageable = pageableCaptor.getValue();

        Sort expectedSort = Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")
        );

        assertAll(
                () -> assertEquals(1, responses.getTotalElements()),
                () -> assertSame(expectedResponse, responses.getContent().get(0)),
                () -> assertEquals(0, capturedPageable.getPageNumber()),
                () -> assertEquals(10, capturedPageable.getPageSize()),
                () -> assertEquals(expectedSort, capturedPageable.getSort())
        );

        verify(modelMapper).map(review, RenterReviewResponseDTO.class);
    }

    @Test
    void shouldReturnOwnerReviewForRequestedRental() {
        RenterReview review = createReview(201L, RENTAL_ID);

        RenterReviewResponseDTO expectedResponse = RenterReviewResponseDTO.builder()
                .id(201L)
                .build();

        when(renterReviewRepository.findByRentalIdAndReviewerId(RENTAL_ID, OWNER_ID))
                .thenReturn(Optional.of(review));

        when(modelMapper.map(review, RenterReviewResponseDTO.class))
                .thenReturn(expectedResponse);

        RenterReviewResponseDTO response = renterReviewService.getOwnerReviewForRental(RENTAL_ID, OWNER_ID);

        assertSame(expectedResponse, response);
    }

    @Test
    void shouldRejectOwnerReviewLookupWhenRentalOwnerPairHasNoReview() {
        when(renterReviewRepository.findByRentalIdAndReviewerId(RENTAL_ID, OWNER_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> renterReviewService.getOwnerReviewForRental(RENTAL_ID, OWNER_ID)
        );

        assertEquals("Renter review not found for this rental", exception.getMessage());

        verifyNoInteractions(modelMapper);
    }

    private RenterReview createReview(Long reviewId, Long rentalId) {
        Rental rental = createRental(RentalStatus.COMPLETED);
        rental.setId(rentalId);

        return RenterReview.builder()
                .id(reviewId)
                .rental(rental)
                .reviewer(rental.getCar().getOwner())
                .rating(5)
                .comment("Responsible renter.")
                .build();
    }

    private Rental createRental(RentalStatus status) {
        User owner = User.builder()
                .id(OWNER_ID)
                .build();

        User renter = User.builder()
                .id(RENTER_ID)
                .build();

        Car car = Car.builder()
                .id(CAR_ID)
                .owner(owner)
                .build();

        return Rental.builder()
                .id(RENTAL_ID)
                .car(car)
                .renter(renter)
                .status(status)
                .build();
    }

    private User prepareReviewLookup(Rental rental, Long userId) {
        User reviewer = User.builder()
                .id(userId)
                .build();

        when(userValidationService.getUserOrThrow(userId))
                .thenReturn(reviewer);

        when(rentalRepository.findById(RENTAL_ID))
                .thenReturn(Optional.of(rental));

        return reviewer;
    }

    private RenterReviewRequestDTO reviewRequest() {
        return RenterReviewRequestDTO.builder()
                .rentalId(RENTAL_ID)
                .rating(5)
                .comment("Responsible renter.")
                .build();
    }
}
