package com.driftify.service.imple;

import com.driftify.exception.InvalidOperationException;
import com.driftify.exception.PhoneNumberAlreadyExistsException;
import com.driftify.mapper.CarResponseMapper;
import com.driftify.model.Car;
import com.driftify.model.User;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.DashboardResponseDTO;
import com.driftify.model.dto.UserPublicResponseDTO;
import com.driftify.model.dto.UserResponseDTO;
import com.driftify.model.dto.UserUpdateDTO;
import com.driftify.model.enumeration.RentalStatus;
import com.driftify.repository.CarRepository;
import com.driftify.repository.CarReviewRepository;
import com.driftify.repository.PaymentRepository;
import com.driftify.repository.RentalRepository;
import com.driftify.repository.RenterReviewRepository;
import com.driftify.repository.UserRepository;
import com.driftify.repository.projection.RatingStats;
import com.driftify.service.UserValidationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    private static final Long USER_ID = 1L;

    private static final String PHONE_NUMBER = "+38970111111";
    private static final String UPDATED_PHONE_NUMBER = "+38970222222";

    @Mock
    private UserRepository userRepository;

    @Mock
    private RentalRepository rentalRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private CarReviewRepository carReviewRepository;

    @Mock
    private RenterReviewRepository renterReviewRepository;

    @Mock
    private CarRepository carRepository;

    @Mock
    private UserValidationService userValidationService;

    @Mock
    private ModelMapper modelMapper;

    @Mock
    private CarResponseMapper carResponseMapper;

    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userService = new UserServiceImpl(
                userRepository,
                rentalRepository,
                paymentRepository,
                carReviewRepository,
                renterReviewRepository,
                carRepository,
                userValidationService,
                modelMapper,
                carResponseMapper
        );
    }

    @Test
    void shouldReturnCurrentUserProfile() {
        User user = createUser();

        UserResponseDTO expectedResponse = UserResponseDTO.builder()
                .id(USER_ID)
                .username("drift_user")
                .build();

        when(userValidationService.getUserOrThrow(USER_ID))
                .thenReturn(user);

        when(modelMapper.map(user, UserResponseDTO.class))
                .thenReturn(expectedResponse);

        UserResponseDTO actualResponse = userService.getMyProfile(USER_ID);

        assertSame(expectedResponse, actualResponse);

        verify(userValidationService).getUserOrThrow(USER_ID);
        verify(modelMapper).map(user, UserResponseDTO.class);
    }

    @Test
    void shouldUpdateProfileWithNormalizedFieldsAndInvalidatePhoneVerification() {
        User user = createUser();

        UserUpdateDTO updateDTO = UserUpdateDTO.builder()
                .firstName("  John  ")
                .lastName("  Doe  ")
                .phoneNumber("  " + UPDATED_PHONE_NUMBER + "  ")
                .profilePictureURL("https://example.com/profile.jpg")
                .build();

        UserResponseDTO expectedResponse = UserResponseDTO.builder()
                .id(USER_ID)
                .firstName("John")
                .lastName("Doe")
                .phoneNumber(UPDATED_PHONE_NUMBER)
                .build();

        when(userValidationService.getUserOrThrow(USER_ID))
                .thenReturn(user);

        when(userRepository.existsByPhoneNumberAndIdNot(UPDATED_PHONE_NUMBER, USER_ID))
                .thenReturn(false);

        when(userRepository.save(user))
                .thenReturn(user);

        when(modelMapper.map(user, UserResponseDTO.class))
                .thenReturn(expectedResponse);

        UserResponseDTO actualResponse = userService.updateMyProfile(
                USER_ID,
                updateDTO
        );

        assertAll(
                () -> assertSame(expectedResponse, actualResponse),
                () -> assertEquals("John", user.getFirstName()),
                () -> assertEquals("Doe", user.getLastName()),
                () -> assertEquals(UPDATED_PHONE_NUMBER, user.getPhoneNumber()),
                () -> assertFalse(user.isPhoneNumberVerified()),
                () -> assertEquals(
                        "https://example.com/profile.jpg",
                        user.getProfilePictureURL()
                )
        );

        verify(userRepository).existsByPhoneNumberAndIdNot(
                UPDATED_PHONE_NUMBER,
                USER_ID
        );

        verify(userRepository).save(user);
    }

    @Test
    void shouldPreservePhoneVerificationWhenPhoneNumberDoesNotChange() {
        User user = createUser();

        UserUpdateDTO updateDTO = UserUpdateDTO.builder()
                .phoneNumber("  " + PHONE_NUMBER + "  ")
                .build();

        UserResponseDTO expectedResponse = UserResponseDTO.builder()
                .id(USER_ID)
                .phoneNumber(PHONE_NUMBER)
                .phoneNumberVerified(true)
                .build();

        when(userValidationService.getUserOrThrow(USER_ID))
                .thenReturn(user);

        when(userRepository.save(user))
                .thenReturn(user);

        when(modelMapper.map(user, UserResponseDTO.class))
                .thenReturn(expectedResponse);

        UserResponseDTO actualResponse = userService.updateMyProfile(
                USER_ID,
                updateDTO
        );

        assertAll(
                () -> assertSame(expectedResponse, actualResponse),
                () -> assertEquals(PHONE_NUMBER, user.getPhoneNumber()),
                () -> assertTrue(user.isPhoneNumberVerified())
        );

        verify(userRepository, never()).existsByPhoneNumberAndIdNot(
                anyString(),
                anyLong()
        );

        verify(userRepository).save(user);
    }

    @Test
    void shouldRejectProfileUpdateWhenPhoneNumberBelongsToAnotherUser() {
        User user = createUser();

        UserUpdateDTO updateDTO = UserUpdateDTO.builder()
                .phoneNumber(UPDATED_PHONE_NUMBER)
                .build();

        when(userValidationService.getUserOrThrow(USER_ID))
                .thenReturn(user);

        when(userRepository.existsByPhoneNumberAndIdNot(UPDATED_PHONE_NUMBER, USER_ID))
                .thenReturn(true);

        PhoneNumberAlreadyExistsException exception = assertThrows(
                PhoneNumberAlreadyExistsException.class,
                () -> userService.updateMyProfile(USER_ID, updateDTO)
        );

        assertEquals(
                "Phone number is already in use",
                exception.getMessage()
        );

        assertAll(
                () -> assertEquals(PHONE_NUMBER, user.getPhoneNumber()),
                () -> assertTrue(user.isPhoneNumberVerified())
        );

        verify(userRepository, never()).save(any(User.class));

        verifyNoInteractions(modelMapper);
    }

    @Test
    void shouldRejectProfileUpdateWithoutProvidedFields() {
        UserUpdateDTO updateDTO = UserUpdateDTO.builder()
                .build();

        InvalidOperationException exception = assertThrows(
                InvalidOperationException.class,
                () -> userService.updateMyProfile(USER_ID, updateDTO)
        );

        assertEquals(
                "At least one profile field must be provided",
                exception.getMessage()
        );

        verifyNoInteractions(
                userRepository,
                rentalRepository,
                carReviewRepository,
                renterReviewRepository,
                carRepository,
                userValidationService,
                modelMapper,
                carResponseMapper
        );
    }

    @Test
    void shouldReturnPublicProfileWithOwnerAndRenterReputation() {
        User user = createUser();

        RatingStats ownerRatingStats = createRatingStats(4.76, 9L);
        RatingStats renterRatingStats = createRatingStats(null, 0L);

        UserPublicResponseDTO publicProfile = UserPublicResponseDTO.builder()
                .id(USER_ID)
                .username("drift_user")
                .build();

        when(userValidationService.getUserOrThrow(USER_ID))
                .thenReturn(user);

        when(carReviewRepository.findRatingStatsByOwnerId(USER_ID))
                .thenReturn(ownerRatingStats);

        when(renterReviewRepository.findRatingStatsByRenterId(USER_ID))
                .thenReturn(renterRatingStats);

        when(rentalRepository.countByCarOwnerIdAndStatus(USER_ID, RentalStatus.COMPLETED))
                .thenReturn(12L);

        when(rentalRepository.countByRenterIdAndStatus(USER_ID, RentalStatus.COMPLETED))
                .thenReturn(7L);

        when(modelMapper.map(user, UserPublicResponseDTO.class))
                .thenReturn(publicProfile);

        UserPublicResponseDTO response = userService.getPublicProfile(USER_ID);

        assertAll(
                () -> assertSame(publicProfile, response),
                () -> assertNotNull(response.getReputation()),
                () -> assertEquals(
                        4.8,
                        response.getReputation().getAsOwner().getAverageRating()
                ),
                () -> assertEquals(
                        9L,
                        response.getReputation().getAsOwner().getReviewCount()
                ),
                () -> assertEquals(
                        12L,
                        response.getReputation().getAsOwner().getCompletedRentals()
                ),
                () -> assertNull(
                        response.getReputation().getAsRenter().getAverageRating()
                ),
                () -> assertEquals(
                        0L,
                        response.getReputation().getAsRenter().getReviewCount()
                ),
                () -> assertEquals(
                        7L,
                        response.getReputation().getAsRenter().getCompletedRentals()
                )
        );
    }

    @Test
    void shouldReturnDashboardWithOwnerAndRenterStatistics() {
        User user = createUser();

        UserResponseDTO profile = UserResponseDTO.builder()
                .id(USER_ID)
                .username("drift_user")
                .build();

        RatingStats ownerRatingStats = createRatingStats(4.76, 9L);
        RatingStats renterRatingStats = createRatingStats(4.94, 6L);

        when(userValidationService.getUserOrThrow(USER_ID))
                .thenReturn(user);

        when(modelMapper.map(user, UserResponseDTO.class))
                .thenReturn(profile);

        when(carReviewRepository.findRatingStatsByOwnerId(USER_ID))
                .thenReturn(ownerRatingStats);

        when(renterReviewRepository.findRatingStatsByRenterId(USER_ID))
                .thenReturn(renterRatingStats);

        when(carRepository.countByOwnerIdAndDeletedAtIsNull(USER_ID))
                .thenReturn(3L);

        when(rentalRepository.countByCarOwnerIdAndStatus(USER_ID, RentalStatus.PENDING))
                .thenReturn(2L);

        when(rentalRepository.countByCarOwnerIdAndStatus(USER_ID, RentalStatus.APPROVED))
                .thenReturn(1L);

        when(rentalRepository.countByCarOwnerIdAndStatus(USER_ID, RentalStatus.PICKED_UP))
                .thenReturn(1L);

        when(rentalRepository.countByCarOwnerIdAndStatus(USER_ID, RentalStatus.RETURNED))
                .thenReturn(4L);

        when(rentalRepository.countByCarOwnerIdAndStatus(USER_ID, RentalStatus.COMPLETED))
                .thenReturn(12L);

        when(paymentRepository.calculateNetRevenueForOwner(USER_ID))
                .thenReturn(new BigDecimal("4200.00"));

        when(rentalRepository.countByRenterId(USER_ID))
                .thenReturn(15L);

        when(rentalRepository.countByRenterIdAndStatus(USER_ID, RentalStatus.PENDING))
                .thenReturn(1L);

        when(rentalRepository.countByRenterIdAndStatus(USER_ID, RentalStatus.APPROVED))
                .thenReturn(2L);

        when(rentalRepository.countByRenterIdAndStatus(USER_ID, RentalStatus.PICKED_UP))
                .thenReturn(0L);

        when(rentalRepository.countByRenterIdAndStatus(USER_ID, RentalStatus.RETURNED))
                .thenReturn(1L);

        when(rentalRepository.countByRenterIdAndStatus(USER_ID, RentalStatus.COMPLETED))
                .thenReturn(7L);

        when(paymentRepository.calculateNetSpentByRenter(USER_ID))
                .thenReturn(new BigDecimal("1600.00"));

        DashboardResponseDTO response = userService.getDashboard(USER_ID);

        assertSame(profile, response.getProfile());

        assertAll(
                () -> assertEquals(3L, response.getAsOwner().getTotalListings()),
                () -> assertEquals(2L, response.getAsOwner().getPendingRequests()),
                () -> assertEquals(1L, response.getAsOwner().getUpcomingRentals()),
                () -> assertEquals(1L, response.getAsOwner().getOngoingRentals()),
                () -> assertEquals(4L, response.getAsOwner().getAwaitingCompletion()),
                () -> assertEquals(12L, response.getAsOwner().getCompletedRentals()),
                () -> assertEquals(
                        new BigDecimal("4200.00"),
                        response.getAsOwner().getTotalRevenue()
                ),
                () -> assertEquals(4.8, response.getAsOwner().getAverageRating()),
                () -> assertEquals(9L, response.getAsOwner().getReviewCount())
        );

        assertAll(
                () -> assertEquals(15L, response.getAsRenter().getTotalRentalRequests()),
                () -> assertEquals(1L, response.getAsRenter().getPendingRequests()),
                () -> assertEquals(2L, response.getAsRenter().getUpcomingRentals()),
                () -> assertEquals(0L, response.getAsRenter().getOngoingRentals()),
                () -> assertEquals(1L, response.getAsRenter().getAwaitingCompletion()),
                () -> assertEquals(7L, response.getAsRenter().getCompletedRentals()),
                () -> assertEquals(
                        new BigDecimal("1600.00"),
                        response.getAsRenter().getTotalSpent()
                ),
                () -> assertEquals(4.9, response.getAsRenter().getAverageRating()),
                () -> assertEquals(6L, response.getAsRenter().getReviewCount())
        );
    }

    @Test
    void shouldReturnPageOfUsersActiveCars() {
        Pageable pageable = PageRequest.of(0, 10);

        Page<Car> cars = new PageImpl<>(
                List.of(Car.builder()
                        .id(10L)
                        .build()
                ),
                pageable,
                1
        );

        Page<CarResponseDTO> expectedResponse = new PageImpl<>(
                List.of(CarResponseDTO.builder()
                        .id(10L)
                        .build()
                ),
                pageable,
                1
        );

        when(carRepository.findByOwnerIdAndDeletedAtIsNull(USER_ID, pageable))
                .thenReturn(cars);

        when(carResponseMapper.toResponse(cars))
                .thenReturn(expectedResponse);

        Page<CarResponseDTO> actualResponse = userService.getMyCars(
                USER_ID,
                pageable
        );

        assertSame(expectedResponse, actualResponse);

        verify(userValidationService).verifyUserExists(USER_ID);
        verify(carRepository).findByOwnerIdAndDeletedAtIsNull(USER_ID, pageable);
        verify(carResponseMapper).toResponse(cars);
    }

    private User createUser() {
        return User.builder()
                .id(USER_ID)
                .username("drift_user")
                .firstName("Original")
                .lastName("Name")
                .phoneNumber(PHONE_NUMBER)
                .isPhoneNumberVerified(true)
                .build();
    }

    private RatingStats createRatingStats(Double averageRating, Long reviewCount) {
        RatingStats ratingStats = mock(RatingStats.class);

        when(ratingStats.getAverageRating())
                .thenReturn(averageRating);

        when(ratingStats.getReviewCount())
                .thenReturn(reviewCount);

        return ratingStats;
    }
}
