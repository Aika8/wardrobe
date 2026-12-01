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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code PUT} and {@code GET /items/{id}/price} over real HTTP against the seed catalogue: a price set is read back, a
 * later one replaces it, 0 (a gift) and the upper bound are kept; a price never set reads as {@code tenge: null},
 * never 0; an unknown item is 404 both ways; a negative, too large, fractional, textual or missing price and an
 * unreadable body are 400 and leave the price as it was. Every body is checked against the contract
 * ({@code api/openapi.yaml}). A fresh context per test, so the price book starts empty each time.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PriceApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema PRICE = schema("ItemPrice");
    static final Schema ERROR = schema("Error");
    static final Schema REQUEST = schema("PriceRequest");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aPriceSetIsReadBack() throws Exception {
        JsonNode set = ok(put("white-shirt", "{\"tenge\": 12000}"));

        assertEquals("white-shirt", set.get("itemId").asString(), set.toString());
        assertEquals(12000L, set.get("tenge").asLong(), set.toString());
        assertEquals(set, ok(get("white-shirt")));
    }

    @Test
    void aLaterPriceReplacesTheEarlierAndTheBoundsAreKept() throws Exception {
        ok(put("navy-trousers", "{\"tenge\": 25000}"));
        ok(put("navy-trousers", "{\"tenge\": 0}"));
        assertEquals(0L, ok(get("navy-trousers")).get("tenge").asLong());

        ok(put("navy-trousers", "{\"tenge\": 100000000}"));
        assertEquals(100_000_000L, ok(get("navy-trousers")).get("tenge").asLong());
    }

    @Test
    void aPriceNeverSetReadsAsNullNotZero() throws Exception {
        ok(put("white-shirt", "{\"tenge\": 12000}"));

        JsonNode unknown = ok(get("blue-jeans"));

        assertEquals("blue-jeans", unknown.get("itemId").asString(), unknown.toString());
        assertTrue(unknown.has("tenge") && unknown.get("tenge").isNull(), unknown.toString());
    }

    @Test
    void anUnknownItemIs404BothWays() throws Exception {
        for (HttpResponse<String> res : List.of(get("no-such-item"), put("no-such-item", "{\"tenge\": 12000}"))) {
            JsonNode error = error(res, 404);
            assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
            assertTrue(error.get("message").asString().contains("no-such-item"), error.toString());
        }
    }

    @Test
    void aBadPriceIs400AndLeavesThePriceAsItWas() throws Exception {
        ok(put("white-shirt", "{\"tenge\": 12000}"));
        JsonNode before = ok(get("white-shirt"));
        List<String> bodies = List.of(
                "{\"tenge\": -1}",
                "{\"tenge\": 100000001}",
                "{\"tenge\": 99999999999999999999999}",
                "{\"tenge\": 12000.5}",
                "{\"tenge\": \"12000\"}",
                "{\"tenge\": null}",
                "{}",
                "[]",
                "not json");
        for (String body : bodies) {
            JsonNode error = error(put("white-shirt", body), 400);
            assertEquals("BAD_REQUEST", error.get("code").asString(), body + " → " + error);
        }
        assertEquals(before, ok(get("white-shirt")));
    }

    @Test
    void aBadPriceOnAnItemWithoutOneLeavesItUnknown() throws Exception {
        error(put("blue-jeans", "{\"tenge\": -1}"), 400);

        assertTrue(ok(get("blue-jeans")).get("tenge").isNull());
    }

    @Test
    void theRequestsInThisTestMatchTheContract() {
        valid(REQUEST, "{\"tenge\": 12000}");
        valid(REQUEST, "{\"tenge\": 0}");
        valid(REQUEST, "{\"tenge\": 100000000}");
        assertTrue(!REQUEST.validate("{\"tenge\": -1}", InputFormat.JSON).isEmpty());
        assertTrue(!REQUEST.validate("{\"tenge\": 100000001}", InputFormat.JSON).isEmpty());
        assertTrue(!REQUEST.validate("{\"tenge\": 12000.5}", InputFormat.JSON).isEmpty());
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static void valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "violated: " + errors + " in " + body);
    }

    URI uri(String id) {
        return URI.create("http://localhost:" + port + "/items/" + id + "/price");
    }

    HttpResponse<String> get(String id) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(id)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> put(String id, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(uri(id))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode ok(HttpResponse<String> res) throws Exception {
        assertEquals(200, res.statusCode(), res.request().uri() + ": " + res.body());
        valid(PRICE, res.body());
        return json.readTree(res.body());
    }

    JsonNode error(HttpResponse<String> res, int status) throws Exception {
        assertEquals(status, res.statusCode(), res.request().uri() + ": " + res.body());
        valid(ERROR, res.body());
        return json.readTree(res.body());
    }
}
