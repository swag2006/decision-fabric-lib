# Decision Fabric Library

This module provides a lightweight, reusable library derived from the
[Decision‑Fabric AI](https://github.com/swag2006/Decision-Fabric-AI) project.  It
exposes a single class, `DecisionFabricEngine`, which uses the Drools DMN engine to
load and evaluate decision tables defined in [DMN 1.4](https://www.omg.org/spec/DMN)
format.  By packaging the rule engine into a plain JAR, you can avoid running
the full Decision‑Fabric service and instead embed your decision logic directly
into any Spring Boot micro‑service.

## Features

- **Zero external services:** all decision evaluation happens in process using
  Drools.
- **Classpath‑based models:** DMN files are read from the `rules` folder on the
  classpath of the consuming application.  You don’t need a database or
  versioned storage to get started.
- **Simple API:** evaluate an entire model or a specific decision with a
  single method call.
- **Compatibility:** uses the same Drools version (`9.44.0.Final`) as the
  original Decision‑Fabric AI project.

- **JSON in/out:** when the library is used within a Spring Boot
  application you can inject the provided `DecisionFabricEvaluator` bean.  It
  accepts a JSON payload as input, evaluates the DMN and returns a JSON
  response.  All JSON parsing/serialization is handled for you.

- **Auto‑configuration:** the library contains an auto‑configuration that
  registers an `ObjectMapper` and a `DecisionFabricEvaluator` if your application
  doesn’t already define them.  You don’t need to add extra
  `@Configuration` classes or tweak component scanning to get started.

## Design & Architecture

The Decision Fabric Library is designed to act as a highly performant, unopinionated engine wrapper while deeply integrating with the Spring ecosystem for web-tier support when required. 

```mermaid
flowchart TD
    HTTP([HTTP Request]) -.->|JSON| RestController[DecisionFabricController]
    JavaCode([Custom Service]) -.->|Map| Engine
    SpringCode([Spring Service]) -.->|JSON| Evaluator

    subgraph Core[Decision Fabric Library Core]
        RestController -->|Passes JSON| Evaluator[DecisionFabricEvaluator]
        Evaluator -->|Parses JSON to Map| Engine[DecisionFabricEngine]
        Engine <-->|1. Lookup or Store| Cache[(DMNRuntime Cache)]
        Engine -->|2. Evaluate| Drools[Drools DMNRuntime]
    end
    
    Cache -. Miss .-> Kie[Drools KieServices & Compiler]
    DMNFiles[(/rules/*.dmn)] -.->|Classpath Read| Kie
```

**Core Components:**
- **`DecisionFabricEngine`**: A pure-Java, static utility that interacts directly with Drools `KieServices` to read and compile models. To maximize performance, it uses a thread-safe `ConcurrentHashMap` to cache compiled `DMNRuntime` instances, ensuring that the resource-intensive compilation stage only happens once per DMN file. 
- **`DecisionFabricEvaluator`**: The Spring-aware evaluator bean processing JSON. It translates raw JSON inputs into Drools map contexts via Jackson's `ObjectMapper` and securely writes the outputs back out to JSON.
- **`DecisionFabricAutoConfiguration`**: An isolated auto-configuration module loaded automatically by Spring Boot (via `META-INF/spring...imports`). It spins up the `ObjectMapper`, `DecisionFabricEvaluator`, and conditionally brings up the `DecisionFabricController`.
- **`DecisionFabricController`**: A pre-bundled `RestController` activated only when Spring Web resides in the host application's classpath. It dynamically exposes evaluation capability over HTTP (`/{dmnFileName}/evaluate`), making rules instantly callable for consumers.

## Usage

### 1. Add the library as a dependency

If you have installed this module into your local Maven repository
(`mvn install`) or published it to a company artifact repository, add the
following to the `<dependencies>` section of your micro‑service’s `pom.xml`:

```xml
<dependency>
    <groupId>com.decisionfabric</groupId>
    <artifactId>decision-fabric-library</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Alternatively, include the JAR directly in your build system’s classpath.

### 2. Put your DMN files in `src/main/resources/rules`

Create a `rules` directory under `src/main/resources` in your service and
populate it with one or more `.dmn` files.  The filename you supply to
`DecisionFabricEngine.evaluate` should be relative to this folder.  For example,
`src/main/resources/rules/loan-eligibility.dmn` would be invoked by passing
`"loan-eligibility.dmn"` as the first parameter.

### 3. Call the engine

Use the static methods on `DecisionFabricEngine` to validate and evaluate models:

```java
import com.decisionfabric.DecisionFabricEngine;

// Example Setup: We are evaluating a theoretical DMN file representing an internal tool for Loan Origination. 
// We want to pass an applicant's age and desired loan amount.
Map<String, Object> inputs = new HashMap<>();
inputs.put("age", 37);
inputs.put("salary", 85000);
inputs.put("creditScore", 720);

// Evaluate the primary decision model implicitly:
// The output map contains resulting fields derived from your model's rules table/logic blocks. E.g.: '{"approved": true, "interestRate": 4.5}'
Map<String, Object> result = DecisionFabricEngine.evaluate("loan-eligibility.dmn", inputs);

// Optionally target a specific decision namespace/node within the table:
Map<String, Object> partialResult = DecisionFabricEngine.evaluate("loan-eligibility.dmn", inputs, "RiskAppraisal");

// Validate a model's syntax and force pre-compilation caching at application startup:
DecisionFabricEngine.validate("loan-eligibility.dmn");

// Process and inspect the output payload results:
result.forEach((k, v) -> System.out.println("Output Node: " + k + " -> Value: " + v));
```

### Using JSON with Spring Boot

Most modern micro‑services expose JSON endpoints. The library includes a fully functioning Spring `RestController` that exposes evaluation implicitly—so you don't even have to write your own controller!

Simply start your Spring Web application (which includes `spring-boot-starter-web`), and an endpoint is automatically exposed under `/api/decision/{dmnFileName}/evaluate`.

```bash
# Example POST request using cURL
curl -X POST http://localhost:8080/api/decision/loan-eligibility.dmn/evaluate \
     -H "Content-Type: application/json" \
     -d '{"age": 37, "salary": 85000}'
```

If you prefer to define your own custom controllers, you can simply disable our controller auto-configuration and inject the `DecisionFabricEvaluator` bean where you need it:

```java
import com.decisionfabric.DecisionFabricEvaluator;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class DecisionController {

    private final DecisionFabricEvaluator evaluator;

    DecisionController(DecisionFabricEvaluator evaluator) {
        this.evaluator = evaluator;
    }

    @PostMapping("/evaluate-my-custom-endpoint")
    public String evaluate(@RequestBody String jsonPayload) {
        // Evaluate using a hardcoded DMN file
        return evaluator.evaluate("loan-eligibility.dmn", jsonPayload);
    }
}
```

If your application does not already define an `ObjectMapper` or a
`DecisionFabricEvaluator`, the library’s auto‑configuration will create them. No additional configuration is necessary.

*Note: The base path of the auto-configured REST controller is configurable by overriding `decisionfabric.endpoint.base-path` in your application properties (default is `/api/decision`).

## Implementation Notes

- The library leverages the Drools `KieServices` API to compile and run DMN
  models.  The `DecisionFabricEngine` caches the compiled `DMNRuntime` internally to
  ensure near-instantaneous query performance upon subsequent evaluations of the same DMN model.
- Logging is provided via SLF4J with Logback as the default runtime
  implementation.  You can override or exclude Logback and provide your
  preferred logging backend if desired.

## Contributing

This module deliberately omits advanced features of the original service,
such as rule set versioning, persistence, auditing and multi‑tenant JWT
authentication.  Those concerns belong to the micro‑service layer.  If you
wish to extend the library to support more complex scenarios (e.g. caching
compiled models or integrating with other DMN engines), pull requests are
welcome.