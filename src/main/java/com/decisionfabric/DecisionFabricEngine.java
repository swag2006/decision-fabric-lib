package com.decisionfabric;

import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.Message;
import org.kie.api.runtime.KieContainer;
import org.kie.dmn.api.core.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A lightweight wrapper around Drools' DMN runtime. This class provides
 * convenience methods to evaluate DMN decision models stored under the
 * {@code rules} folder on the classpath. It eliminates the need for a
 * standalone service by allowing micro‑services to embed decision logic as
 * simple DMN files. Example usage:
 *
 * <pre>{@code
 * Map<String, Object> inputs = Map.of(
 *     "age", 42,
 *     "riskCategory", "HIGH"
 * );
 * Map<String, Object> result = DecisionFabricEngine.evaluate("loan-eligibility.dmn", inputs);
 * }
 * </pre>
 *
 * When using this library, place your DMN models in
 * {@code src/main/resources/rules} of your consuming project. The class
 * loader will locate them automatically.
 */
public final class DecisionFabricEngine {

    private static final Logger LOG = LoggerFactory.getLogger(DecisionFabricEngine.class);
    private static final String RULES_PATH_PREFIX = "/rules/";
    private static final Map<String, DMNRuntime> RUNTIME_CACHE = new ConcurrentHashMap<>();

    private DecisionFabricEngine() {
        // static only
    }

    /**
     * Evaluate all decisions defined in the supplied DMN model.
     *
     * @param dmnFileName the file name of the DMN model stored under {@code src/main/resources/rules}
     * @param inputData   a map of input variables
     * @return a map of outputs produced by the evaluation
     */
    public static Map<String, Object> evaluate(String dmnFileName, Map<String, Object> inputData) {
        return evaluate(dmnFileName, inputData, null);
    }

    /**
     * Evaluate a specific decision within a DMN model.
     *
     * @param dmnFileName  the file name of the DMN model
     * @param inputData    variables for the decision
     * @param decisionName the name or namespace of the decision to evaluate
     * @return a map containing the evaluation outputs
     */
    public static Map<String, Object> evaluate(String dmnFileName, Map<String, Object> inputData, String decisionName) {
        DMNRuntime runtime = RUNTIME_CACHE.computeIfAbsent(dmnFileName, DecisionFabricEngine::loadRuntime);
        DMNModel model = selectModel(runtime, decisionName);
        
        DMNContext context = runtime.newContext();
        if (inputData != null) {
            inputData.forEach(context::set);
        }
        
        DMNResult result = runtime.evaluateAll(model, context);
        if (result.hasErrors()) {
            result.getMessages().stream()
                .filter(msg -> msg.getSeverity() == DMNMessage.Severity.ERROR)
                .forEach(msg -> LOG.warn("DMN evaluation error: {}", msg.getMessage()));
        }
        
        Map<String, Object> outputs = new HashMap<>();
        result.getContext().getAll().forEach(outputs::put);
        return outputs;
    }

    /**
     * Validate that a DMN model can be successfully loaded and compiled.
     *
     * @param dmnFileName the file name of the DMN model
     */
    public static void validate(String dmnFileName) {
        RUNTIME_CACHE.computeIfAbsent(dmnFileName, DecisionFabricEngine::loadRuntime);
    }

    /**
     * Clears the compiled DMN runtime cache.
     */
    public static void clearCache() {
        RUNTIME_CACHE.clear();
    }

    private static DMNRuntime loadRuntime(String dmnFileName) {
        String resourcePath = dmnFileName;
        if (!dmnFileName.startsWith("/")) {
            resourcePath = RULES_PATH_PREFIX + dmnFileName;
        }

        try (InputStream dmnStream = DecisionFabricEngine.class.getResourceAsStream(resourcePath)) {
            if (dmnStream == null) {
                throw new IllegalArgumentException("Unable to locate DMN resource '" + resourcePath + "'. " +
                        "Ensure your DMN file is placed in src/main/resources/rules of the consuming project.");
            }

            KieServices kieServices = KieServices.Factory.get();
            KieFileSystem kfs = kieServices.newKieFileSystem();
            String kfsPath = "src/main/resources" + resourcePath;
            kfs.write(kfsPath, kieServices.getResources().newInputStreamResource(dmnStream));
            
            KieBuilder kieBuilder = kieServices.newKieBuilder(kfs).buildAll();
            if (kieBuilder.getResults().hasMessages(Message.Level.ERROR)) {
                throw new RuntimeException("Error compiling DMN model " + dmnFileName + ": " +
                        kieBuilder.getResults().getMessages(Message.Level.ERROR));
            }
            
            KieContainer kieContainer = kieServices.newKieContainer(kieServices.getRepository().getDefaultReleaseId());
            return kieContainer.getKieRuntime(DMNRuntime.class);
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new RuntimeException("Failed to load DMN runtime for " + dmnFileName, ex);
        }
    }

    private static DMNModel selectModel(DMNRuntime runtime, String decisionName) {
        List<DMNModel> models = runtime.getModels();
        if (models.isEmpty()) {
            throw new IllegalStateException("No DMN models available in runtime");
        }
        if (decisionName == null || decisionName.isBlank()) {
            return models.get(0);
        }
        for (DMNModel model : models) {
            if (decisionName.equals(model.getName()) || decisionName.equals(model.getNamespace())) {
                return model;
            }
        }
        throw new IllegalArgumentException("Decision model '" + decisionName + "' not found");
    }
}