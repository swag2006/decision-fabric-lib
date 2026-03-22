package com.decisionfabric.autoconfigure;

import com.decisionfabric.DecisionFabricEvaluator;
import com.decisionfabric.web.DecisionFabricController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Auto‑configuration for the Decision Fabric library. When this module is
 * present on the classpath of a Spring Boot application, Spring will
 * automatically register a {@link DecisionFabricEvaluator} bean if none already exists.
 * It will also supply an {@link ObjectMapper} if the application does not
 * declare one. Consumers can override these beans by defining their own
 * equivalents.
 */
@Configuration
@ConditionalOnClass(DecisionFabricEvaluator.class)
public class DecisionFabricAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper decisionFabricObjectMapper() {
        return new ObjectMapper();
    }

    @Bean
    @ConditionalOnMissingBean
    public DecisionFabricEvaluator decisionFabricEvaluator(ObjectMapper objectMapper) {
        return new DecisionFabricEvaluator(objectMapper);
    }
    
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(name = "org.springframework.web.bind.annotation.RestController")
    @ConditionalOnWebApplication
    public DecisionFabricController decisionFabricController(DecisionFabricEvaluator evaluator) {
        return new DecisionFabricController(evaluator);
    }
}