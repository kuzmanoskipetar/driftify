package com.driftify.config;

import com.driftify.model.Car;
import com.driftify.model.dto.CarResponseDTO;
import org.modelmapper.ModelMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ModelMapperConfig {

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();

        modelMapper.createTypeMap(Car.class, CarResponseDTO.class)
                .addMappings(mapper -> {
                    mapper.map(src -> src.getOwner().getId(), CarResponseDTO::setOwnerId);
                });

        return modelMapper;
    }
}
