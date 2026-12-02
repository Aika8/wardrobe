package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * The Expo web build (another local port) may send a JSON {@code POST} to {@code /trips/departures} and
 * {@code /trips/returns}; other origins may not.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TripMovesCorsTest {

    static final List<String> PATHS = List.of("/trips/departures", "/trips/returns");

    @LocalServerPort
    int port;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void localOriginMayPostJson() throws Exception {
        for (String path : PATHS) {
            HttpResponse<String> res = preflight(path, "http://localhost:8081");

            assertEquals(200, res.statusCode(), path + ": " + res.body());
            assertEquals("http://localhost:8081", res.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
            assertTrue(res.headers().firstValue("Access-Control-Allow-Methods").orElse("").contains("POST"),
                    res.headers().map().toString());
            assertTrue(res.headers().firstValue("Access-Control-Allow-Headers").orElse("").toLowerCase()
                    .contains("content-type"), res.headers().map().toString());
        }
    }

    @Test
    void foreignOriginMayNot() throws Exception {
        for (String path : PATHS) {
            HttpResponse<String> res = preflight(path, "http://example.org");

            assertEquals(403, res.statusCode(), path + ": " + res.body());
            assertTrue(res.headers().firstValue("Access-Control-Allow-Origin").isEmpty(),
                    res.headers().map().toString());
        }
    }

    HttpResponse<String> preflight(String path, String origin) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "content-type")
                .build(), HttpResponse.BodyHandlers.ofString());
    }
}
