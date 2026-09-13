package com.driftify.service.imple;

import com.driftify.exception.*;
import com.driftify.model.Car;
import com.driftify.model.Rental;
import com.driftify.model.RenterReview;
import com.driftify.model.User;
import com.driftify.model.dto.RenterReviewRequestDTO;
import com.driftify.model.dto.RenterReviewResponseDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.RenterReviewRepository;
import com.driftify.service.UserValidationService;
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