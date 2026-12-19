package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.SynthesizingMethodParameter;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import wardrobe.app.web.SingleQueryValues;

/**
 * Every route a controller of {@code wardrobe.app.web} serves takes exactly the query parameter names the contract
 * ({@code api/openapi.yaml}) declares for that path and method: a client built from the contract sends those names,
 * so a name the controller spells differently is silently ignored or refused. The server's names are the
 * {@code @RequestParam} names of non-{@code Map} parameters plus the names a {@code Map} parameter reads, which are
 * the repeatable ones of {@link SingleQueryValues#REPEATABLE}. The contract's names are the {@code in: query}
 * parameters at path and operation level, a {@code $ref} to {@code components/parameters} followed. Path variables
 * are compared by position, as {@code ContractRoutesTest} does; a route missing from the contract is that test's
 * concern, and a contract route nobody serves yet is allowed (contract first).
 */
@SpringBootTest
class QueryNamesContractTest {

    private static final Set<String> HTTP_METHODS =
            Set.of("get", "put", "post", "delete", "patch", "head", "options", "trace");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;

    @Test
    void everyRouteTakesTheContractsQueryNames() throws IOException {
        Map<String, Set<String>> server = serverNames();
        assertFalse(server.isEmpty(), "no route found in wardrobe.app.web: the test reads the wrong mapping");
        assertTrue(server.values().stream().anyMatch(names -> !names.isEmpty()),
                "no query parameter found on any route: the test reads the parameters wrongly");

        List<String> mismatches = compare(contractNames(), server);
        assertTrue(mismatches.isEmpty(), () -> "query parameter names differ from api/openapi.yaml:\n"
                + String.join("\n", mismatches));
    }

    @Test
    void aMismatchNamesTheRouteAndBothSets() {
        List<String> mismatches = compare(
                Map.of("GET /x", Set.of("a"), "GET /y", Set.of("c")),
                Map.of("GET /x", Set.of("a", "b"), "GET /y", Set.of("c")));
        assertEquals(List.of("GET /x: contract has [a], server has [a, b]"), mismatches);
    }

    @Test
    void aServedRouteTheContractLacksIsComparedWithNoNames() {
        assertEquals(List.of("GET /z: contract has [], server has [n]"),
                compare(Map.of(), Map.of("GET /z", Set.of("n"))));
        assertEquals(List.of(), compare(Map.of("GET /only-in-contract", Set.of("n")), Map.of()));
    }

    /** One line per served route whose names differ from the contract's, sorted by route. */
    static List<String> compare(Map<String, Set<String>> contract, Map<String, Set<String>> server) {
        List<String> mismatches = new ArrayList<>();
        for (Map.Entry<String, Set<String>> route : new TreeMap<>(server).entrySet()) {
            Set<String> declared = new TreeSet<>(contract.getOrDefault(route.getKey(), Set.of()));
            Set<String> served = new TreeSet<>(route.getValue());
            if (!declared.equals(served)) {
                mismatches.add(route.getKey() + ": contract has " + declared + ", server has " + served);
            }
        }
        return mismatches;
    }

    private Map<String, Set<String>> serverNames() {
        DefaultParameterNameDiscoverer discoverer = new DefaultParameterNameDiscoverer();
        Map<String, Set<String>> routes = new TreeMap<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : mapping.getHandlerMethods().entrySet()) {
            if (!"wardrobe.app.web".equals(entry.getValue().getBeanType().getPackageName())) {
                continue; // Spring's own handlers, such as /error
            }
            RequestMappingInfo info = entry.getKey();
            Method method = entry.getValue().getMethod();
            for (String pattern : info.getPatternValues()) {
                // A handler with no method condition is not in the contract; ContractRoutesTest reports it.
                for (RequestMethod httpMethod : info.getMethodsCondition().getMethods()) {
                    String route = httpMethod.name() + " " + ContractRoutesTest.normalise(pattern);
                    Set<String> names = new TreeSet<>();
                    for (int i = 0; i < method.getParameterCount(); i++) {
                        MethodParameter parameter = SynthesizingMethodParameter.forExecutable(method, i);
                        parameter.initParameterNameDiscovery(discoverer);
                        RequestParam annotation = parameter.getParameterAnnotation(RequestParam.class);
                        if (annotation == null) {
                            continue;
                        }
                        if (Map.class.isAssignableFrom(parameter.getParameterType())) {
                            names.addAll(SingleQueryValues.REPEATABLE.getOrDefault(
                                    httpMethod.name() + " " + pattern, Set.of()));
                        } else {
                            names.add(annotation.name().isEmpty() ? parameter.getParameterName() : annotation.name());
                        }
                    }
                    routes.put(route, names);
                }
            }
        }
        return routes;
    }

    private static Map<String, Set<String>> contractNames() throws IOException {
        JsonNode root;
        try (InputStream in = QueryNamesContractTest.class.getResourceAsStream("/openapi.yaml")) {
            if (in == null) {
                throw new IllegalStateException("api/openapi.yaml is not on the test classpath");
            }
            root = new ObjectMapper(new YAMLFactory()).readTree(in);
        }
        Map<String, Set<String>> routes = new TreeMap<>();
        for (Map.Entry<String, JsonNode> path : root.path("paths").properties()) {
            JsonNode pathItem = path.getValue();
            for (Map.Entry<String, JsonNode> operation : pathItem.properties()) {
                if (!HTTP_METHODS.contains(operation.getKey())) {
                    continue;
                }
                Set<String> names = new TreeSet<>();
                addQueryNames(root, pathItem.path("parameters"), names);
                addQueryNames(root, operation.getValue().path("parameters"), names);
                routes.put(operation.getKey().toUpperCase(Locale.ROOT) + " "
                        + ContractRoutesTest.normalise(path.getKey()), names);
            }
        }
        return routes;
    }

    private static void addQueryNames(JsonNode root, JsonNode parameters, Set<String> names) {
        for (JsonNode parameter : parameters) {
            JsonNode resolved = parameter;
            if (parameter.has("$ref")) {
                String ref = parameter.get("$ref").asText();
                String prefix = "#/components/parameters/";
                if (!ref.startsWith(prefix)) {
                    throw new IllegalStateException("unexpected parameter $ref in api/openapi.yaml: " + ref);
                }
                resolved = root.path("components").path("parameters").path(ref.substring(prefix.length()));
                if (resolved.isMissingNode()) {
                    throw new IllegalStateException("unresolved parameter $ref in api/openapi.yaml: " + ref);
                }
            }
            if ("query".equals(resolved.path("in").asText())) {
                names.add(resolved.path("name").asText());
            }
        }
    }
}
