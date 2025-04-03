package com.driftify.config;

import com.driftify.model.Car;
import com.driftify.model.CarAvailability;
import com.driftify.model.CarImage;
import com.driftify.model.Rental;
import com.driftify.model.dto.CarImageResponseDTO;
import com.driftify.model.dto.CarResponseDTO;
import com.driftify.model.dto.RentalResponseDTO;
import com.driftify.model.dto.RentalStatusResponseDTO;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.stream.Collectors;

@Configuration
public class ModelMapperConfig {

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();

        modelMapper.createTypeMap(Car.class, CarResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(src -> src.getOwner().getId(), CarResponseDTO::setOwnerId);
                    mapper.map(src -> src.getAvailability() != null ?
                                    src.getAvailability().stream()
                                            .map(CarAvailability::getUnavailableDate)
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

        return modelMapper;
    }
}
