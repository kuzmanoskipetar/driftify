package com.driftify.review.service.impl;

import com.driftify.exception.*;
import com.driftify.car.listing.exception.CarNotFoundException;
import com.driftify.car.listing.model.Car;
import com.driftify.review.model.CarReview;
import com.driftify.rental.model.Rental;
import com.driftify.rental.exception.RentalNotFoundException;
import com.driftify.user.model.User;
import com.driftify.review.dto.CarReviewRequestDTO;
import com.driftify.review.dto.CarReviewResponseDTO;
import com.driftify.rental.model.enumeration.RentalStatus;
import com.driftify.review.repository.CarReviewRepository;
import com.driftify.rental.repository.RentalRepository;
import com.driftify.review.repository.projection.RatingStats;
import com.driftify.car.listing.service.CarValidationService;
import com.driftify.user.service.UserValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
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
class CarReviewServiceImplTest {

    private static final Long OWNER_ID = 1L;
    private static final Long RENTER_ID = 2L;
    private static final Long UNRELATED_USER_ID = 3L;
    private static final Long CAR_ID = 10L;
    private static final Long RENTAL_ID = 100L;

    @Mock
    private CarReviewRepository carReviewRepository;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private CarValidationService carValidationService;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private ModelMapper modelMapper;

    @Mock
    private RatingStats ratingStats;

    private CarReviewServiceImpl carReviewService;

    @BeforeEach
    void setUp() {
        carReviewService = new CarReviewServiceImpl(
                carReviewRepository,
                userValidationService,
                carValidationService,
                rentalRepository,
                modelMapper
        );
    }

    @Test
    void shouldCreateReviewAndUpdateRoundedCarRatingStatistics() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        User reviewer = prepareReviewLookup(rental, RENTER_ID);
        CarReviewRequestDTO request = reviewRequest();

        Car lockedCar = Car.builder()
                .id(CAR_ID)
                .averageRating(4.5)
                .reviewCount(2L)
                .build();

        CarReviewResponseDTO expectedResponse = CarReviewResponseDTO.builder()
                .rentalId(RENTAL_ID)
                .rating(request.getRating())
                .comment(request.getComment())
                .build();

        when(carReviewRepository.existsByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID))
                .thenReturn(false);

        when(carValidationService.getCarForUpdateOrThrow(CAR_ID))
                .thenReturn(lockedCar);

        when(carReviewRepository.saveAndFlush(any(CarReview.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(carReviewRepository.findRatingStatsByCarId(CAR_ID))
                .thenReturn(ratingStats);

        when(ratingStats.getAverageRating())
                .thenReturn(4.666666);
        when(ratingStats.getReviewCount())
                .thenReturn(3L);

        when(modelMapper.map(any(CarReview.class), eq(CarReviewResponseDTO.class)))
                .thenReturn(expectedResponse);

        CarReviewResponseDTO actualResponse = carReviewService.createReview(RENTER_ID, request);

        ArgumentCaptor<CarReview> reviewCaptor = ArgumentCaptor.forClass(CarReview.class);

        InOrder persistenceOrder = inOrder(carValidationService, carReviewRepository);

        persistenceOrder.verify(carValidationService).getCarForUpdateOrThrow(CAR_ID);

        persistenceOrder.verify(carReviewRepository).existsByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID);

        persistenceOrder.verify(carReviewRepository).saveAndFlush(reviewCaptor.capture());

        persistenceOrder.verify(carReviewRepository).findRatingStatsByCarId(CAR_ID);

        CarReview savedReview = reviewCaptor.getValue();

        assertAll(
                () -> assertSame(rental, savedReview.getRental()),
                () -> assertSame(reviewer, savedReview.getReviewer()),
                () -> assertEquals(request.getRating(), savedReview.getRating()),
                () -> assertEquals(request.getComment(), savedReview.getComment()),
                () -> assertEquals(4.7, lockedCar.getAverageRating(), 0.000001),
                () -> assertEquals(Long.valueOf(3), lockedCar.getReviewCount()),
                () -> assertSame(expectedResponse, actualResponse)
        );
    }

    @Test
    void shouldRejectCarReviewByUserWhoIsNotTheRenter() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, UNRELATED_USER_ID);

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> carReviewService.createReview(UNRELATED_USER_ID, reviewRequest())
        );

        assertEquals("Only the renter can review the car", exception.getMessage());

        verify(carReviewRepository, never()).saveAndFlush(any(CarReview.class));

        verifyNoInteractions(carValidationService, modelMapper);
    }

    @ParameterizedTest
    @EnumSource(
            value = RentalStatus.class,
            names = "COMPLETED",
            mode = EnumSource.Mode.EXCLUDE
    )
    void shouldRejectCarReviewBeforeRentalIsCompleted(RentalStatus rentalStatus) {
        Rental rental = createRental(rentalStatus);
        prepareReviewLookup(rental, RENTER_ID);

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("Car reviews can only be created for completed rentals", exception.getMessage());

        verify(carReviewRepository, never()).saveAndFlush(any(CarReview.class));

        verifyNoInteractions(carValidationService, modelMapper);
    }

    @Test
    void shouldRejectDuplicateCarReviewForSameRental() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, RENTER_ID);

        when(carValidationService.getCarForUpdateOrThrow(CAR_ID))
                .thenReturn(rental.getCar());

        when(carReviewRepository.existsByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("You have already reviewed this car rental", exception.getMessage());

        verify(carReviewRepository, never()).saveAndFlush(any(CarReview.class));

        verify(carValidationService).getCarForUpdateOrThrow(CAR_ID);
        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectCarReviewWhenRentalDoesNotExist() {
        User reviewer = User.builder()
                .id(RENTER_ID)
                .build();

        when(userValidationService.getUserOrThrow(RENTER_ID))
                .thenReturn(reviewer);

        when(rentalRepository.findById(RENTAL_ID))
                .thenReturn(Optional.empty());

        RentalNotFoundException exception = assertThrows(
                RentalNotFoundException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("Rental not found", exception.getMessage());

        verifyNoInteractions(carReviewRepository, carValidationService, modelMapper);
    }

    @Test
    void shouldRejectCarReviewWhenCarForRatingUpdateDoesNotExist() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, RENTER_ID);

        when(carValidationService.getCarForUpdateOrThrow(CAR_ID))
                .thenThrow(new CarNotFoundException("Car with ID: " + CAR_ID + " does not exist"));

        CarNotFoundException exception = assertThrows(
                CarNotFoundException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("Car with ID: " + CAR_ID + " does not exist", exception.getMessage());

        verify(carReviewRepository, never()).existsByRentalIdAndReviewerId(anyLong(), anyLong());

        verify(carReviewRepository, never()).saveAndFlush(any(CarReview.class));

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectCarReviewWhenRenterIsAlsoCarOwner() {
        Rental rental = createRental(RentalStatus.COMPLETED);

        rental.getCar().setOwner(rental.getRenter());

        prepareReviewLookup(rental, RENTER_ID);

        UnauthorizedOperationException exception = assertThrows(
                UnauthorizedOperationException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("The car owner cannot review their own car", exception.getMessage());

        verifyNoInteractions(
                carReviewRepository,
                carValidationService,
                modelMapper
        );
    }

    @Test
    void shouldMapReviewPageAndPreservePaginationMetadata() {
        CarReview firstReview = createReview(201L, 101L);
        CarReview secondReview = createReview(202L, 102L);

        CarReviewResponseDTO firstResponse = CarReviewResponseDTO.builder()
                .id(201L)
                .build();

        CarReviewResponseDTO secondResponse = CarReviewResponseDTO.builder()
                .id(202L)
                .build();

        Page<CarReview> repositoryPage = new PageImpl<>(
                List.of(firstReview, secondReview),
                PageRequest.of(1, 2),
                5
        );

        when(carValidationService.getCarOrThrow(CAR_ID))
                .thenReturn(firstReview.getRental().getCar());

        when(carReviewRepository.findByRentalCarId(eq(CAR_ID), any(Pageable.class)))
                .thenReturn(repositoryPage);

        when(modelMapper.map(firstReview, CarReviewResponseDTO.class))
                .thenReturn(firstResponse);

        when(modelMapper.map(secondReview, CarReviewResponseDTO.class))
                .thenReturn(secondResponse);

        Page<CarReviewResponseDTO> responsePage = carReviewService.getReviewsByCar(CAR_ID, 1, 2);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(carReviewRepository).findByRentalCarId(eq(CAR_ID), pageableCaptor.capture());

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
    }

    @Test
    void shouldReturnPaginatedReviewsWrittenByRequestedReviewer() {
        CarReview review = createReview(201L, RENTAL_ID);

        CarReviewResponseDTO expectedResponse = CarReviewResponseDTO.builder()
                .id(201L)
                .build();

        Page<CarReview> repositoryPage = new PageImpl<>(
                List.of(review),
                PageRequest.of(0, 10),
                1
        );

        when(carReviewRepository.findByReviewerId(eq(RENTER_ID), any(Pageable.class)))
                .thenReturn(repositoryPage);

        when(modelMapper.map(review, CarReviewResponseDTO.class))
                .thenReturn(expectedResponse);

        Page<CarReviewResponseDTO> responses = carReviewService.getReviewsByReviewer(
                RENTER_ID,
                0,
                10
        );

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);

        verify(userValidationService).verifyUserExists(RENTER_ID);
        verify(carReviewRepository).findByReviewerId(
                eq(RENTER_ID),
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

        verify(modelMapper).map(review, CarReviewResponseDTO.class);
    }

    @Test
    void shouldReturnReviewForRequestedRentalAndReviewer() {
        CarReview review = createReview(201L, RENTAL_ID);

        CarReviewResponseDTO expectedResponse = CarReviewResponseDTO.builder()
                .id(201L)
                .build();

        when(carReviewRepository.findByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID))
                .thenReturn(Optional.of(review));

        when(modelMapper.map(review, CarReviewResponseDTO.class))
                .thenReturn(expectedResponse);

        CarReviewResponseDTO response = carReviewService.getReviewByRentalAndUser(RENTAL_ID, RENTER_ID);

        assertSame(expectedResponse, response);
    }

    @Test
    void shouldRejectReviewLookupWhenRentalReviewerPairHasNoReview() {
        when(carReviewRepository.findByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> carReviewService.getReviewByRentalAndUser(RENTAL_ID, RENTER_ID)
        );

        assertEquals("Car review not found for this rental", exception.getMessage());

        verifyNoInteractions(modelMapper);
    }

    private CarReview createReview(Long reviewId, Long rentalId) {
        Rental rental = createRental(RentalStatus.COMPLETED);
        rental.setId(rentalId);

        return CarReview.builder()
                .id(reviewId)
                .rental(rental)
                .reviewer(rental.getRenter())
                .rating(5)
                .comment("An enjoyable rental.")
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

    private CarReviewRequestDTO reviewRequest() {
        return CarReviewRequestDTO.builder()
                .rentalId(RENTAL_ID)
                .rating(5)
                .comment("Clean car and an easy pickup.")
                .build();
    }
}
