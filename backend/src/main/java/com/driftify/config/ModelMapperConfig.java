package com.driftify.config;

import com.driftify.model.Car;
import com.driftify.model.CarAvailability;
import com.driftify.model.dto.CarResponseDTO;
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

        return modelMapper;
    }
}
