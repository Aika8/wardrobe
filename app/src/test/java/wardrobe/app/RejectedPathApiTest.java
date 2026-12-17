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
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An item id with an encoded {@code /}, {@code \}, NUL or invalid UTF-8 is refused by the container before Spring
 * sees the request; the answer is still the contract's {@code Error} (code {@code BAD_REQUEST}), not the
 * container's HTML page. Sent over real HTTP so the raw encoded path reaches the server undecoded.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RejectedPathApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @ValueSource(strings = {"/items/%2F", "/items/a%2Fb/history", "/items/%5C", "/items/%00", "/items/%FF",
        "/items/a%2Fb/status"})
    void containerRejectedIdIsTheContractsError(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                path + " → " + response.headers());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), path + ": " + errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        assertFalse(body.get("message").asString().contains("<"), body.toString());
    }

    @Test
    void anOrdinaryUnknownIdIsStillNotFound() throws Exception {
        HttpResponse<String> response = get("/items/no-such-item");
        assertEquals(404, response.statusCode(), response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("UNKNOWN_ITEM", body.get("code").asString(), body.toString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
