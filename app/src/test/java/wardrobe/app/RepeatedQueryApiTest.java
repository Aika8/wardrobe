package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.web.SingleQueryValues;

/**
 * A query parameter not declared repeatable in the contract and given twice is a 400 {@code Error} naming it, on every
 * endpoint, instead of Spring's silent "first value wins" or comma join; the contract's repeatable arrays still take
 * several values. The set of repeatable parameters in the code equals the {@code type: array} query parameters of
 * {@code api/openapi.yaml}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RepeatedQueryApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/weather/needs?celsius=20&celsius=-10           | celsius",
            "/items?status=CLEAN&status=IN_WASH              | status",
            "/items?status=IN_WASH&status=CLEAN              | status",
            "/items?q=navy&q=shirt                           | q",
            "/outfits/suggestions?limit=1&limit=3            | limit",
            "/stats/stuck?days=1&days=30                     | days",
            "/items/white-shirt/outfits?celsius=5&celsius=6  | celsius"})
    void aSingleParameterGivenTwiceIsA400(String path, String parameter) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        assertEquals("the parameter " + parameter + " must be given once", body.get("message").asString());
        assertEquals(1, body.get("fields").size(), body.toString());
        assertEquals(parameter, body.get("fields").get(0).asString(), body.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/items?type=TOP&type=DRESS",
            "/items?colour=NAVY&colour=WHITE",
            "/items?season=WINTER&season=SPRING",
            "/items?status=CLEAN&type=TOP&type=BOTTOM&q=navy",
            "/weather/needs?celsius=20"})
    void repeatableOrSingleParametersStillWork(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(200, response.statusCode(), path + " → " + response.body());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/items?type=TOP&type=DRESS  | 200",
            "/items?type=TOP             | 200",
            "/items?q=a&q=b              | 400"})
    void headFollowsTheGetRules(String path, int status) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method("HEAD", HttpRequest.BodyPublishers.noBody()).build();
        HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
        assertEquals(status, response.statusCode(), "HEAD " + path);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/items?%FF=a&%FE=b", "/items?%FF=a&%FF=b", "/items?%C3=a&%C3=b"})
    void aNameThatIsNotUtf8IsLeftToThePercentEncodingAnswer(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        assertTrue(body.get("message").asString().startsWith("the query string must be percent-encoded UTF-8"),
                body.toString());
        assertFalse(body.has("fields"), body.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/items?=a&=b", "/weather/needs?celsius=1&=a&=b", "/items?%20=a&+=b&=c&=d"})
    void anEmptyNameGivenTwiceNamesNoField(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        if (body.has("fields")) {
            body.get("fields").forEach(f -> assertFalse(f.asString().isEmpty(), body.toString()));
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/items?%71=a&q=b              | q",
            "/items?%D1%88=a&%D1%88=b      | ш",
            "/items?q+x=a&q%20x=b          | q x"})
    void anEncodedNameIsCountedDecoded(String path, String parameter) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals(parameter, body.get("fields").get(0).asString(), body.toString());
    }

    @Test
    void theNameDecoderIsStrictUtf8() {
        assertEquals("ш", SingleQueryValues.decoded("%D1%88"));
        assertEquals("a b", SingleQueryValues.decoded("a+b"));
        assertEquals("q", SingleQueryValues.decoded("q"));
        assertEquals(null, SingleQueryValues.decoded("%FF"));
        assertEquals(null, SingleQueryValues.decoded("%C3"));
        assertEquals(null, SingleQueryValues.decoded("%ZZ"));
        assertEquals(null, SingleQueryValues.decoded("a%4"));
        assertEquals("\uFFFD", SingleQueryValues.decoded("%EF%BF%BD"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/items?type=TOP&type=DRESS", "/items?q=a&q=b"})
    void optionsIsLeftToSpring(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody()).build();
        HttpResponse<Void> response = http.send(request, HttpResponse.BodyHandlers.discarding());
        assertEquals(200, response.statusCode(), "OPTIONS " + path);
        assertTrue(response.headers().firstValue("Allow").isPresent(), "OPTIONS " + path + " has an Allow header");
    }

    @Test
    void theRepeatableParametersAreTheContractsArrays() throws IOException {
        assertEquals(arrayQueryParameters(contract()), SingleQueryValues.REPEATABLE);
    }

    @Test
    void theContractReaderFindsInlineAndReferencedArrays() {
        String yaml = """
                paths:
                  /a:
                    get:
                      parameters:
                        - name: one
                          in: query
                          schema: { type: string }
                        - name: many
                          in: query
                          schema:
                            type: array
                            items: { type: string }
                        - $ref: '#/components/parameters/Shared'
                        - $ref: '#/components/parameters/Single'
                      responses:
                        '200':
                          content:
                            application/json:
                              schema:
                                type: array
                  /b/{id}:
                    post:
                      parameters:
                        - name: id
                          in: path
                          schema: { type: array }
                components:
                  parameters:
                    Shared:
                      name: shared
                      in: query
                      schema: { type: array, items: { type: string } }
                    Single:
                      name: single
                      in: query
                      schema: { type: integer }
                  schemas:
                    X:
                      type: array
                """;
        assertEquals(Map.of("GET /a", Set.of("many", "shared")), arrayQueryParameters(yaml));
    }

    /** Query parameters with {@code type: array}, per {@code "<METHOD> <path>"}; read as text, no YAML library. */
    static Map<String, Set<String>> arrayQueryParameters(String yaml) {
        List<String> lines = yaml.lines().toList();
        int components = lines.indexOf("components:");
        assertFalse(components < 0, "no components");
        Map<String, List<String>> shared = new HashMap<>();
        int at = lines.subList(components, lines.size()).indexOf("  parameters:");
        if (at >= 0) {
            for (List<String> block : blocks(lines, components + at + 1, 4)) {
                shared.put(block.getFirst().strip().replace(":", ""), block);
            }
        }
        Map<String, Set<String>> found = new HashMap<>();
        String path = null;
        String method = null;
        for (int i = lines.indexOf("paths:") + 1; i < components; i++) {
            String line = lines.get(i);
            if (indent(line) == 2 && line.strip().startsWith("/")) {
                path = line.strip().substring(0, line.strip().length() - 1);
            } else if (indent(line) == 4 && line.strip().endsWith(":")) {
                method = line.strip().replace(":", "").toUpperCase(Locale.ROOT);
            } else if (indent(line) == 6 && line.strip().equals("parameters:")) {
                for (List<String> item : items(lines, i + 1)) {
                    List<String> parameter = item;
                    String ref = item.getFirst().strip();
                    if (ref.startsWith("- $ref:")) {
                        String name = ref.substring(ref.lastIndexOf('/') + 1).replace("'", "").replace("\"", "");
                        parameter = shared.get(name);
                        assertNotNull(parameter, "no components/parameters/" + name);
                    }
                    if (isQueryArray(parameter)) {
                        found.computeIfAbsent(method + " " + path, k -> new HashSet<>()).add(nameOf(parameter));
                    }
                }
            }
        }
        return found;
    }

    private static boolean isQueryArray(List<String> parameter) {
        return parameter.stream().anyMatch(l -> l.replace("- ", "").strip().equals("in: query"))
                && parameter.stream().anyMatch(l -> l.contains("type: array"));
    }

    private static String nameOf(List<String> parameter) {
        for (String line : parameter) {
            String s = line.replace("- ", "").strip();
            if (s.startsWith("name:")) {
                return s.substring("name:".length()).strip();
            }
        }
        throw new AssertionError("a parameter without a name: " + parameter);
    }

    /** The list items ({@code - …}) starting at {@code from}, each with its continuation lines. */
    private static List<List<String>> items(List<String> lines, int from) {
        List<List<String>> items = new ArrayList<>();
        if (from >= lines.size() || !lines.get(from).strip().startsWith("- ")) {
            return items;
        }
        int dash = indent(lines.get(from));
        for (int i = from; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            if (indent(line) < dash || (indent(line) == dash && !line.strip().startsWith("- "))) {
                break;
            }
            if (indent(line) == dash) {
                items.add(new ArrayList<>());
            }
            items.getLast().add(line);
        }
        return items;
    }

    /** The keys indented by {@code depth} starting at {@code from}, each with its deeper lines. */
    private static List<List<String>> blocks(List<String> lines, int from, int depth) {
        List<List<String>> blocks = new ArrayList<>();
        for (int i = from; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            if (indent(line) < depth) {
                break;
            }
            if (indent(line) == depth) {
                blocks.add(new ArrayList<>());
            }
            blocks.getLast().add(line);
        }
        return blocks;
    }

    private static int indent(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') {
            n++;
        }
        return n;
    }

    private static String contract() throws IOException {
        try (InputStream in = RepeatedQueryApiTest.class.getClassLoader().getResourceAsStream("openapi.yaml")) {
            assertNotNull(in, "openapi.yaml is not on the test classpath");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
