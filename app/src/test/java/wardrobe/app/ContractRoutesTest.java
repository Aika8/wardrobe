package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

/**
 * Every route a controller of {@code wardrobe.app.web} serves is listed in the contract ({@code api/openapi.yaml}):
 * the client is built from the contract, so a served route missing there is a route nobody can reach. Path variables
 * are compared by position ({@code /items/{id}} matches {@code /items/{itemId}}). The reverse is not asserted: a
 * contract-first task may list a path before any controller serves it.
 */
@SpringBootTest
class ContractRoutesTest {

    private static final Set<String> HTTP_METHODS =
            Set.of("get", "put", "post", "delete", "patch", "head", "options", "trace");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping mapping;

    @Test
    void everyServedRouteIsInTheContract() throws IOException {
        Set<String> contract = contractRoutes();
        Set<String> served = servedRoutes();
        assertFalse(served.isEmpty(), "no route found in wardrobe.app.web: the test reads the wrong mapping");

        Set<String> missing = new TreeSet<>(served);
        missing.removeAll(contract);
        assertTrue(missing.isEmpty(), () -> "served by a controller but missing from api/openapi.yaml: " + missing);
    }

    @Test
    void pathVariablesAreComparedByPosition() {
        assertTrue(normalise("/items/{id}/items/{itemId}").equals(normalise("/items/{x}/items/{y}")));
        assertFalse(normalise("/items/{id}").equals(normalise("/items/orphans")));
    }

    private Set<String> servedRoutes() {
        Set<String> routes = new TreeSet<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : mapping.getHandlerMethods().entrySet()) {
            if (!"wardrobe.app.web".equals(entry.getValue().getBeanType().getPackageName())) {
                continue; // Spring's own handlers, such as /error
            }
            RequestMappingInfo info = entry.getKey();
            Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
            for (String pattern : info.getPatternValues()) {
                if (methods.isEmpty()) {
                    routes.add("ANY " + normalise(pattern)); // never in the contract, so it is reported
                }
                for (RequestMethod method : methods) {
                    routes.add(method.name() + " " + normalise(pattern));
                }
            }
        }
        return routes;
    }

    @SuppressWarnings("unchecked")
    private static Set<String> contractRoutes() throws IOException {
        Map<String, Object> root;
        try (InputStream in = ContractRoutesTest.class.getResourceAsStream("/openapi.yaml")) {
            if (in == null) {
                throw new IllegalStateException("api/openapi.yaml is not on the test classpath");
            }
            root = new Yaml().load(in);
        }
        Set<String> routes = new TreeSet<>();
        Map<String, Object> paths = (Map<String, Object>) root.get("paths");
        for (Map.Entry<String, Object> path : paths.entrySet()) {
            for (String key : ((Map<String, Object>) path.getValue()).keySet()) {
                if (HTTP_METHODS.contains(key)) {
                    routes.add(key.toUpperCase(Locale.ROOT) + " " + normalise(path.getKey()));
                }
            }
        }
        return routes;
    }

    /** Replaces every path variable by {@code {}}, so variables match by position, not by name. */
    static String normalise(String path) {
        return path.replaceAll("\\{[^}/]*}", "{}");
    }
}
