package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A boolean in a query is exactly {@code true} or {@code false}: Spring's tolerant words ({@code yes}, {@code 1},
 * {@code on}, upper case) answer 400 {@code Error} naming the parameter on every endpoint that takes rain or snow,
 * each body valid against the contract; {@code true} and {@code false} still answer 200.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StrictQueryApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "/weather/needs?celsius=5&rain=yes                          | rain",
            "/weather/needs?celsius=5&rain=1                            | rain",
            "/weather/needs?celsius=5&snow=on                           | snow",
            "/weather/needs?celsius=5&rain=no                           | rain",
            "/weather/needs?celsius=5&snow=0                            | snow",
            "/weather/needs?celsius=5&rain=False                        | rain",
            "/outfits/today?occasion=OFFICE&celsius=5&rain=TRUE         | rain",
            "/outfits/today?occasion=OFFICE&celsius=5&snow=off          | snow",
            "/outfits/suggestions?celsius=5&rain=yes                    | rain",
            "/items/white-shirt/outfits?celsius=5&snow=1                | snow"})
    void aWordThatIsNotTrueOrFalseIsA400(String path, String parameter) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(400, response.statusCode(), path + " → " + response.body());
        List<Error> errors = ERROR.validate(response.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString(), body.toString());
        assertTrue(body.get("message").asString().contains(parameter), body.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/weather/needs?celsius=5&rain=true&snow=false",
            "/weather/needs?celsius=5&rain=false&snow=true",
            "/outfits/suggestions?celsius=5&rain=true&snow=false"})
    void trueAndFalseStillWork(String path) throws Exception {
        HttpResponse<String> response = get(path);
        assertEquals(200, response.statusCode(), path + " → " + response.body());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
