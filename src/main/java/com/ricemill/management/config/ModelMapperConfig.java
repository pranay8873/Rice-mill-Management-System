package com.ricemill.management.config;

import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures a single shared {@link ModelMapper} instance.
 *
 * <p>{@link MatchingStrategies#STRICT} is used so that a source field is mapped only when the
 * destination has an identically named property. This prevents accidental mappings between
 * similarly named fields and makes DTO/entity mapping predictable.</p>
 */
@Configuration
public class ModelMapperConfig {

    @Bean
    public ModelMapper modelMapper() {
        ModelMapper modelMapper = new ModelMapper();
        modelMapper.getConfiguration()
                .setMatchingStrategy(MatchingStrategies.STRICT)
                .setFieldMatchingEnabled(true)
                .setAmbiguityIgnored(true);
        return modelMapper;
    }
}
