package com.decisionfabric;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.util.Assert;

import java.io.IOException;
import java.util.Map;

/**
 * Spring‑aware wrapper for {@link DecisionFabricEngine}. This component takes JSON
 * payloads as input, delegates evaluation to {@link DecisionFabricEngine} and
 * returns JSON output. Consumers can inject this bean and call its methods
 * without needing to manually parse or format JSON.
 */
public class DecisionFabricEvaluator {

    private final ObjectMapper objectMapper;

    public DecisionFabricEvaluator(ObjectMapper objectMapper) {
        Assert.notNull(objectMapper, "ObjectMapper must not be null");
        this.objectMapper = objectMapper;
    }

    /**
     * Evaluate a DMN model with JSON input and return a JSON output.
     *
     * @param dmnFileName the DMN file to evaluate (relative to the {@code rules} resource folder)
     * @param jsonInput   a JSON object containing the input variables
     * @return a JSON object representing the evaluation result
     */
    public String evaluate(String dmnFileName, String jsonInput) {
        try {
            Map<String, Object> inputMap = objectMapper.readValue(jsonInput, new TypeReference<>() {});
            Map<String, Object> result = DecisionFabricEngine.evaluate(dmnFileName, inputMap);
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to evaluate JSON input", e);
        }
    }

    /**
     * Evaluate a DMN model with JSON input and bind the outputs to a typed domain object.
     *
     * @param dmnFileName the DMN file to evaluate
     * @param jsonInput   JSON payload containing input variables
     * @param outputType  the expected output type
     * @return the evaluation result converted to the specified type
     */
    public <T> T evaluate(String dmnFileName, String jsonInput, Class<T> outputType) {
        try {
            Map<String, Object> inputMap = objectMapper.readValue(jsonInput, new TypeReference<>() {});
            Map<String, Object> result = DecisionFabricEngine.evaluate(dmnFileName, inputMap);
            return objectMapper.convertValue(result, outputType);
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to evaluate JSON input", e);
        }
    }
}