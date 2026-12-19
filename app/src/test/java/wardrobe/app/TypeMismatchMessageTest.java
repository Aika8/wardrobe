package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.occasion.Occasion;

/**
 * A typed query parameter on a controller without advice of its own: a value that is not one of an enum's
 * constants answers 400 {@code Error} listing that enum's names (not the item statuses), any other mistyped value
 * answers "is not valid"; both name the parameter in {@code fields} and validate against the contract.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TypeMismatchMessageTest.Probe.class)
class TypeMismatchMessageTest {

    @RestController
    static class Probe {

        @GetMapping("/test-probe/occasion")
        String occasion(@RequestParam Occasion occasion) {
            return occasion.name();
        }

        @GetMapping("/test-probe/number")
        String number(@RequestParam int n) {
            return Integer.toString(n);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aWrongEnumValueListsThatEnumsNames() throws Exception {
        String names = Arrays.stream(Occasion.values()).map(Enum::name).collect(Collectors.joining(", "));
        JsonNode body = badRequest("/test-probe/occasion?occasion=PARTY");
        assertEquals("the parameter occasion must be one of " + names, body.get("message").asString());
        assertEquals(List.of("occasion"), fields(body));
        assertFalse(body.toString().contains("IN_WASH"), body.toString());
    }

    @Test
    void aMistypedNumberIsNotValid() throws Exception {
        JsonNode body = badRequest("/test-probe/number?n=x");
        assertEquals("the parameter n is not valid", body.get("message").asString());
        assertEquals(List.of("n"), fields(body));
        assertFalse(body.toString().contains("IN_WASH"), body.toString());
    }

    @Test
    void goodValuesStillWork() throws Exception {
        assertEquals(200, get("/test-probe/occasion?occasion=OFFICE").statusCode());
        assertEquals(200, get("/test-probe/number?n=3").statusCode());
    }

    private JsonNode badRequest(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        List<Error> errors = StrictQueryApiTest.ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        return body;
    }

    private static List<String> fields(JsonNode body) {
        return body.get("fields").valueStream().map(JsonNode::asString).toList();
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
