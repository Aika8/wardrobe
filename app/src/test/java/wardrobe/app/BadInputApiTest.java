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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A malformed body, an unknown path and a wrong method each answer with the contract's {@code Error}, never with
 * Spring's default {@code {timestamp, status, error, path}} or a class name.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BadInputApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void malformedJsonIs400() throws Exception {
        HttpResponse<String> res = send("PUT", "/items/white-shirt/status", "{");

        assertError(res, 400, "BAD_REQUEST");
    }

    @Test
    void unknownPathIs404() throws Exception {
        HttpResponse<String> res = send("GET", "/nowhere", null);

        assertError(res, 404, "NOT_FOUND");
    }

    @Test
    void wrongMethodIs405() throws Exception {
        HttpResponse<String> res = send("DELETE", "/items", null);

        assertError(res, 405, "METHOD_NOT_ALLOWED");
        assertTrue(res.headers().firstValue("Allow").orElse("").contains("GET"), res.headers().map().toString());
    }

    void assertError(HttpResponse<String> res, int status, String code) throws Exception {
        assertEquals(status, res.statusCode(), res.body());
        List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), () -> res.body() + " " + errors);
        JsonNode body = json.readTree(res.body());
        assertEquals(code, body.get("code").asString());
        assertFalse(body.has("fields"), "an empty fields list is left out: " + res.body());
        String message = body.get("message").asString();
        assertFalse(message.contains("Exception") || message.contains("wardrobe.") || message.contains("\tat "),
                "no class name or stack trace: " + message);
    }

    HttpResponse<String> send(String method, String path, String body) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (body == null) {
            req.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            req.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }
}
