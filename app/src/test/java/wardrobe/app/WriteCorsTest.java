package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** The Expo web build (another local port) may POST JSON and DELETE; a foreign origin may do neither. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WriteCorsTest {

    static final String LOCAL = "http://localhost:8081";
    static final String FOREIGN = "http://example.com";

    @LocalServerPort
    int port;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void localOriginMayPostJson() throws Exception {
        HttpResponse<String> res = preflight(LOCAL, "POST", "content-type");

        assertAllowed(res, "POST");
        assertTrue(res.headers().firstValue("Access-Control-Allow-Headers").orElse("").toLowerCase()
                .contains("content-type"), res.headers().map().toString());
    }

    @Test
    void localOriginMayDelete() throws Exception {
        assertAllowed(preflight(LOCAL, "DELETE", null), "DELETE");
    }

    @Test
    void foreignOriginMayNotPost() throws Exception {
        assertRefused(preflight(FOREIGN, "POST", "content-type"));
    }

    @Test
    void foreignOriginMayNotDelete() throws Exception {
        assertRefused(preflight(FOREIGN, "DELETE", null));
    }

    static void assertAllowed(HttpResponse<String> res, String method) {
        assertEquals(200, res.statusCode(), res.body());
        assertEquals(LOCAL, res.headers().firstValue("Access-Control-Allow-Origin").orElse(""));
        assertTrue(res.headers().firstValue("Access-Control-Allow-Methods").orElse("").contains(method),
                res.headers().map().toString());
    }

    static void assertRefused(HttpResponse<String> res) {
        assertEquals(403, res.statusCode(), res.body());
        assertTrue(res.headers().firstValue("Access-Control-Allow-Origin").isEmpty(), res.headers().map().toString());
    }

    HttpResponse<String> preflight(String origin, String method, String headers) throws Exception {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items"))
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .header("Origin", origin)
                .header("Access-Control-Request-Method", method);
        if (headers != null) {
            req.header("Access-Control-Request-Headers", headers);
        }
        return http.send(req.build(), HttpResponse.BodyHandlers.ofString());
    }
}
