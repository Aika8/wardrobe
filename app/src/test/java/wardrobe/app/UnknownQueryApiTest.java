package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A query parameter name the route does not declare is a 400 {@code Error} naming it, over real HTTP, instead of
 * being dropped silently (DECISIONS.md, AUTO-20261208-1); declared names, the repeatable arrays of {@code GET /items}
 * and CORS preflights still pass.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UnknownQueryApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/items?colur=NAVY          | colur  | colour, q, season, status, type",
            "/stats/stuck?day=1         | day    | asOf, days, status",
            "/occasions?foo=1           | foo    | none",
            "/items?status=CLEAN&foo=1  | foo    | colour, q, season, status, type"})
    void anUndeclaredNameIsA400NamingIt(String path, String parameter, String known) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        assertEquals(1, body.get("fields").size(), body.toString());
        assertEquals(parameter, body.get("fields").get(0).asString(), body.toString());
        assertEquals("the parameter " + parameter + " is not known here; known: " + known,
                body.get("message").asString());
    }

    @Test
    void aBrokenEncodingOnARouteThatReadsNoParameterIsA400() throws Exception {
        HttpResponse<String> response = get("/occasions?x=%FF");
        assertEquals(400, response.statusCode(), response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        assertTrue(body.get("message").asString().startsWith("the query string must be percent-encoded UTF-8"),
                body.toString());
        assertFalse(body.has("fields"), body.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/items?status=CLEAN&type=TOP&type=DRESS&colour=NAVY&season=WINTER&q=shirt",
            "/weather/needs?celsius=5&rain=true&snow=false",
            "/stats/stuck?status=IN_WASH&days=3&asOf=2026-12-01",
            "/items",
            "/occasions"})
    void declaredNamesStillWork(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(200, response.statusCode(), path + " → " + response.body());
    }

    @Test
    void aCorsPreflightIsNotRefused() throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + "/items?foo=1"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", "http://localhost:8081")
                .header("Access-Control-Request-Method", "GET")
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("http://localhost:8081",
                response.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
    }

    @Test
    void aRepeatedUndeclaredNameIsStillReportedAsRepeated() throws Exception {
        HttpResponse<String> response = get("/items?foo=1&foo=2");
        assertEquals(400, response.statusCode(), response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("the parameter foo must be given once", body.get("message").asString(), body.toString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
