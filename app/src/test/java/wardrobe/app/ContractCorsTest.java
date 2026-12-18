package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Every operation of the contract ({@code api/openapi.yaml}) passes the CORS preflight of the Expo web build (another
 * local port): a route or method added later cannot work in tests and on the phone yet fail only on the web.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ContractCorsTest {

    static final String LOCAL = "http://localhost:8081";
    static final String ID = "white-shirt";

    static final Pattern PATH = Pattern.compile("^  (/[^:]+):$");
    static final Pattern METHOD = Pattern.compile("^    (get|put|post|patch|delete):$");
    static final Pattern REQUEST_BODY = Pattern.compile("^      requestBody:$");
    static final Pattern PLACEHOLDER = Pattern.compile("\\{[^}/]+}");

    record Operation(String path, String method, boolean hasBody) {
        String name() {
            return method + " " + path;
        }
    }

    @LocalServerPort
    int port;

    final HttpClient http = HttpClient.newHttpClient();

    @TestFactory
    Stream<DynamicTest> everyContractOperationPassesPreflight() throws IOException {
        List<Operation> operations = operations();
        assertFalse(operations.isEmpty(), "no operations read from openapi.yaml");
        return operations.stream().map(op -> DynamicTest.dynamicTest(op.name(), () -> assertAllowed(op)));
    }

    void assertAllowed(Operation op) throws Exception {
        String url = "http://localhost:" + port + PLACEHOLDER.matcher(op.path()).replaceAll(ID);
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", LOCAL)
                .header("Access-Control-Request-Method", op.method());
        if (op.hasBody()) {
            req.header("Access-Control-Request-Headers", "content-type");
        }
        HttpResponse<String> res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());

        String where = op.name() + " (preflight " + url + "): " + res.headers().map();
        assertEquals(200, res.statusCode(), where + " " + res.body());
        assertEquals(LOCAL, res.headers().firstValue("Access-Control-Allow-Origin").orElse(""), where);
        assertTrue(res.headers().firstValue("Access-Control-Allow-Methods").orElse("").contains(op.method()), where);
        if (op.hasBody()) {
            assertTrue(res.headers().firstValue("Access-Control-Allow-Headers").orElse("")
                    .toLowerCase(Locale.ROOT).contains("content-type"), where);
        }
    }

    /** Path keys and the method keys under them, as the contract writes them; {@code requestBody} marks a body. */
    static List<Operation> operations() throws IOException {
        List<String> lines;
        try (InputStream in = ContractCorsTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            if (in == null) {
                throw new IllegalStateException("openapi.yaml is not on the test classpath");
            }
            lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        }
        List<Operation> operations = new ArrayList<>();
        String path = null;
        String method = null;
        boolean body = false;
        for (String line : lines) {
            Matcher p = PATH.matcher(line);
            Matcher m = METHOD.matcher(line);
            boolean leavesOperation = !line.isBlank() && !line.startsWith("      ");
            if (method != null && leavesOperation) {
                operations.add(new Operation(path, method, body));
                method = null;
            }
            if (p.matches()) {
                path = p.group(1);
            } else if (m.matches() && path != null) {
                method = m.group(1).toUpperCase(Locale.ROOT);
                body = false;
            } else if (method != null && REQUEST_BODY.matcher(line).matches()) {
                body = true;
            } else if (!line.isBlank() && !line.startsWith("  ")) {
                path = null; // left the paths: section
            }
        }
        if (method != null) {
            operations.add(new Operation(path, method, body));
        }
        return operations;
    }
}
