package com.driftify.service.imple;

import com.driftify.exception.*;
import com.driftify.model.Car;
import com.driftify.model.CarReview;
import com.driftify.model.Rental;
import com.driftify.model.User;
import com.driftify.model.dto.CarReviewRequestDTO;
import com.driftify.model.dto.CarReviewResponseDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.CarReviewRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.projection.RatingStats;
import com.driftify.service.CarValidationService;
import com.driftify.service.UserValidationService;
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
    private CarRepository carRepository;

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
                carRepository,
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

        when(carRepository.findByIdForRatingUpdate(CAR_ID))
                .thenReturn(Optional.of(lockedCar));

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

        InOrder persistenceOrder = inOrder(carRepository, carReviewRepository);

        persistenceOrder.verify(carRepository).findByIdForRatingUpdate(CAR_ID);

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

        verifyNoInteractions(carRepository, modelMapper);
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

        verifyNoInteractions(carRepository, modelMapper);
    }

    @Test
    void shouldRejectDuplicateCarReviewForSameRental() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, RENTER_ID);

        when(carReviewRepository.existsByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID))
                .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
                DuplicateResourceException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("You have already reviewed this car rental", exception.getMessage());

        verify(carReviewRepository, never()).saveAndFlush(any(CarReview.class));

        verifyNoInteractions(carRepository, modelMapper);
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

        verifyNoInteractions(carReviewRepository, carRepository, modelMapper);
    }

    @Test
    void shouldRejectCarReviewWhenCarForRatingUpdateDoesNotExist() {
        Rental rental = createRental(RentalStatus.COMPLETED);
        prepareReviewLookup(rental, RENTER_ID);

        when(carReviewRepository.existsByRentalIdAndReviewerId(RENTAL_ID, RENTER_ID))
                .thenReturn(false);

        when(carRepository.findByIdForRatingUpdate(CAR_ID))
                .thenReturn(Optional.empty());

        CarNotFoundException exception = assertThrows(
                CarNotFoundException.class,
                () -> carReviewService.createReview(RENTER_ID, reviewRequest())
        );

        assertEquals("Car not found", exception.getMessage());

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
                carRepository,
                modelMapper
        );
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