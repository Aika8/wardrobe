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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * An error answer keeps its 4xx status when the request's {@code Accept} excludes JSON: the body is still the
 * contract's {@code Error} as {@code application/json}, never a 500 from failing to write it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NonJsonAcceptApiTest {

    static final Schema ERROR = SchemaRegistry.withDialect(Dialects.getOpenApi31())
            .getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    final HttpClient http = HttpClient.newHttpClient();

    HttpResponse<String> get(String pathAndQuery, String accept) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + pathAndQuery))
                        .header("Accept", accept)
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @ParameterizedTest
    @CsvSource({
            "/items/nope, text/plain, 404",
            "/weather/needs?celsius=999999, text/plain, 400",
            "/weather/needs?celsius=abc, text/plain, 400",
            "/items/nope, text/html, 404",
            "/items/nope, image/png, 404",
            "/no/such/path, text/plain, 404",
    })
    void anErrorKeepsItsStatusAndIsTheContractsJson(String pathAndQuery, String accept, int status) throws Exception {
        HttpResponse<String> res = get(pathAndQuery, accept);

        assertEquals(status, res.statusCode(), res.body());
        assertTrue(res.headers().firstValue("Content-Type").orElse("").startsWith("application/json"),
                () -> res.headers().map().toString());
        List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), () -> res.body() + " " + errors);
    }

    @Test
    void aRequestThatAcceptsJsonIsAnsweredAsBefore() throws Exception {
        HttpResponse<String> res = get("/items/nope", "application/json");

        assertEquals(404, res.statusCode());
        assertTrue(res.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertTrue(ERROR.validate(res.body(), InputFormat.JSON).isEmpty(), res.body());
    }
}
