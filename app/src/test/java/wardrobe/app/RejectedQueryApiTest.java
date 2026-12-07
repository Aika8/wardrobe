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
 * A query string whose percent-encoding is not valid UTF-8 is refused before any controller sees it; the answer is
 * still the contract's {@code Error} (code {@code BAD_REQUEST}), not the framework's default body. Sent over real HTTP
 * so the raw bytes reach the server undecoded.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RejectedQueryApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @ValueSource(strings = {"/items?q=%FF", "/items?q=%ED%A0%80", "/items?status=%FF"})
    void invalidPercentEncodingIsTheContractsError(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                response.headers().toString());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
    }

    @Test
    void validEncodingStillWorks() throws Exception {
        HttpResponse<String> response = get("/items?q=%D1%88%D0%B0%D1%80%D1%84");
        assertEquals(200, response.statusCode(), response.body());
    }

    @Test
    void oversizedFormBodyKeepsTheContainersStatus() throws Exception {
        String body = "a=" + "x".repeat(3 * 1024 * 1024);
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/wear"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(413, response.statusCode(), response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode json = this.json.readTree(response.body());
        assertFalse(json.get("message").asString().contains("query string"), json.toString());
    }

    @Test
    void badlyEncodedFormBodyDoesNotBlameTheQueryString() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/wear"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("a=%FF"))
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(400, response.statusCode(), response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode json = this.json.readTree(response.body());
        assertFalse(json.get("message").asString().contains("query string"), json.toString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
