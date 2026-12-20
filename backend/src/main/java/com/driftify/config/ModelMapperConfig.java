package com.driftify.config;

import com.driftify.car.availability.dto.CarAvailabilityDTO;
import com.driftify.car.availability.dto.CarAvailabilityResponseDTO;
import com.driftify.car.availability.model.CarAvailability;
import com.driftify.car.dto.AddressDTO;
import com.driftify.car.dto.CarResponseDTO;
import com.driftify.car.image.dto.CarImageResponseDTO;
import com.driftify.car.image.model.CarImage;
import com.driftify.car.model.Car;
import com.driftify.model.*;
import com.driftify.model.dto.*;
import com.driftify.model.embedded.Address;
import com.driftify.rental.dto.RentalResponseDTO;
import com.driftify.rental.dto.RentalStatusResponseDTO;
import com.driftify.rental.model.Rental;
import com.driftify.review.dto.CarReviewResponseDTO;
import com.driftify.review.dto.RenterReviewResponseDTO;
import com.driftify.review.model.CarReview;
import com.driftify.review.model.RenterReview;
import com.driftify.user.dto.UserPublicResponseDTO;
import com.driftify.user.dto.UserResponseDTO;
import com.driftify.user.model.User;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.stream.Collectors;

@Configuration
public class ModelMapperConfig {

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();

        modelMapper.getConfiguration().setAmbiguityIgnored(true);
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);

        modelMapper.createTypeMap(Car.class, CarResponseDTO.class).addMappings(mapper -> {
            mapper.map(src -> src.getOwner().getId(), CarResponseDTO::setOwnerId);
            mapper.map(src -> src.getAvailability() != null ? src.getAvailability().stream().map(a -> CarAvailabilityDTO.builder().unavailableDate(a.getUnavailableDate()).reason(a.getReason() != null ? a.getReason().name() : null).build()).collect(Collectors.toList()) : new ArrayList<>(), CarResponseDTO::setUnavailableDates);
        });

        modelMapper.createTypeMap(Rental.class, RentalResponseDTO.class).addMappings(mapper -> {
            mapper.map(src -> src.getCar().getId(), RentalResponseDTO::setCarId);
            mapper.map(src -> src.getRenter().getId(), RentalResponseDTO::setRenterId);
        });

        modelMapper.createTypeMap(Rental.class, RentalStatusResponseDTO.class).addMappings(mapper -> {
            mapper.map(Rental::getStatus, RentalStatusResponseDTO::setNewStatus);
            mapper.map(Rental::getStatusUpdatedAt, RentalStatusResponseDTO::setUpdatedAt);
        });

        modelMapper.createTypeMap(CarImage.class, CarImageResponseDTO.class);

        modelMapper.createTypeMap(CarReview.class, CarReviewResponseDTO.class).addMappings(mapper -> {
            mapper.map(source -> source.getRental().getId(), CarReviewResponseDTO::setRentalId);
            mapper.map(source -> source.getRental().getCar().getId(), CarReviewResponseDTO::setCarId);
            mapper.map(source -> source.getReviewer().getId(), CarReviewResponseDTO::setReviewerId);
            mapper.map(CarReview::getReviewerFullName, CarReviewResponseDTO::setReviewerName);
        });

        modelMapper.createTypeMap(RenterReview.class, RenterReviewResponseDTO.class).addMappings(mapper -> {
            mapper.map(source -> source.getRental().getId(), RenterReviewResponseDTO::setRentalId);
            mapper.map(source -> source.getRental().getRenter().getId(), RenterReviewResponseDTO::setRenterId);
            mapper.map(source -> source.getReviewer().getId(), RenterReviewResponseDTO::setReviewerId);
            mapper.map(RenterReview::getReviewerFullName, RenterReviewResponseDTO::setReviewerName);
        });

        modelMapper.createTypeMap(User.class, UserResponseDTO.class).addMappings(mapper -> {
            mapper.map(User::isEmailVerified, UserResponseDTO::setEmailVerified);
        });

        modelMapper.createTypeMap(User.class, UserPublicResponseDTO.class).addMappings(mapper -> mapper.map(User::getCreatedAt, UserPublicResponseDTO::setMemberSince));

        modelMapper.createTypeMap(CarAvailability.class, CarAvailabilityResponseDTO.class).addMappings(mapper -> mapper.map(src -> src.getCar().getId(), CarAvailabilityResponseDTO::setCarId));

        modelMapper.createTypeMap(Address.class, AddressDTO.class);
        modelMapper.createTypeMap(AddressDTO.class, Address.class);

        return modelMapper;
    }
}
