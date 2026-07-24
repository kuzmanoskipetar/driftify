package com.driftify.config;

import com.driftify.model.*;
import com.driftify.model.dto.*;
import com.driftify.model.embedded.Address;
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

        modelMapper.createTypeMap(Car.class, CarResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(src -> src.getOwner().getId(), CarResponseDTO::setOwnerId);
                    mapper.map(src -> src.getAvailability() != null ?
                                    src.getAvailability()
                                            .stream()
                                            .map(a -> CarAvailabilityDTO.builder()
                                                    .unavailableDate(a.getUnavailableDate())
                                                    .reason(a.getReason() != null ? a.getReason().name() : null)
                                                    .build())
                                            .collect(Collectors.toList()) :
                                    new ArrayList<>(),
                            CarResponseDTO::setUnavailableDates);
                });

        modelMapper.createTypeMap(Rental.class, RentalResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(src -> src.getCar().getId(), RentalResponseDTO::setCarId);
                    mapper.map(src -> src.getRenter().getId(), RentalResponseDTO::setRenterId);
                });

        modelMapper.createTypeMap(Rental.class, RentalStatusResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(Rental::getStatus, RentalStatusResponseDTO::setNewStatus);
                    mapper.map(Rental::getStatusUpdatedAt, RentalStatusResponseDTO::setUpdatedAt);
                });

        modelMapper.createTypeMap(CarImage.class, CarImageResponseDTO.class);

        modelMapper.createTypeMap(Review.class, ReviewResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(src -> src.getRental().getId(), ReviewResponseDTO::setRentalId);
                    mapper.map(src -> src.getRental().getCar().getId(), ReviewResponseDTO::setCarId);
                    mapper.map(src -> src.getReviewer().getId(), ReviewResponseDTO::setReviewerId);
                    mapper.map(Review::getReviewerFullName, ReviewResponseDTO::setReviewerName);
                });

        modelMapper.createTypeMap(User.class, UserResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(User::isEmailVerified, UserResponseDTO::setEmailVerified);
                    mapper.map(User::isPhoneNumberVerified, UserResponseDTO::setPhoneNumberVerified);
                });

        modelMapper.createTypeMap(User.class, UserPublicResponseDTO.class)
                .addMappings(mapper ->
                        mapper.map(User::getCreatedAt, UserPublicResponseDTO::setMemberSince)
                );

        modelMapper.createTypeMap(CarAvailability.class, CarAvailabilityResponseDTO.class)
                .addMappings(mapper ->
                        mapper.map(src -> src.getCar().getId(), CarAvailabilityResponseDTO::setCarId)
                );

        modelMapper.createTypeMap(Address.class, AddressDTO.class);
        modelMapper.createTypeMap(AddressDTO.class, Address.class);

        return modelMapper;
    }
}
