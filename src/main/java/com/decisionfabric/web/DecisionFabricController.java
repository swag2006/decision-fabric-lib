package com.decisionfabric.web;

import com.decisionfabric.DecisionFabricEvaluator;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * An auto-configured REST controller that exposes DMN evaluation over HTTP.
 * This class is loaded automatically if Spring Web is present in the consuming
 * application context.
 */
@RestController
@RequestMapping("${decisionfabric.endpoint.base-path:/api/decision}")
public class DecisionFabricController {

    private final DecisionFabricEvaluator evaluator;

    public DecisionFabricController(DecisionFabricEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    /**
     * Evaluates a given DMN file dynamically via an HTTP POST request.
     * 
     * @param dmnFileName The name of the DMN file to evaluate (e.g., loan-eligibility.dmn)
     * @param jsonPayload The JSON body containing the input request variables
     * @return Evaluation output in JSON format
     */
    @PostMapping("/{dmnFileName}/evaluate")
    public String evaluateDynamic(@PathVariable String dmnFileName, @RequestBody String jsonPayload) {
        return evaluator.evaluate(dmnFileName, jsonPayload);
    }
}
