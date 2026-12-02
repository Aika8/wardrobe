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
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code PUT /items/{id}/status} records into the status history and {@code GET /items/{id}/history} reads it back,
 * over real HTTP against the seed catalogue with the server's clock fixed on one day: a seed item has no changes and
 * an unknown {@code since}; each accepted PUT adds exactly one change dated by the clock; a refused PUT (409) and an
 * unknown item (404) add nothing. Every body is checked against the contract. A fresh context per test, so the
 * history and the catalogue start as seeded.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class StatusHistoryApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema HISTORY = schema("StatusHistory");
    static final Schema ERROR = schema("Error");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    /** The fixed "today" of the server in this test. */
    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @TestConfiguration
    static class FixedDay {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(TODAY.atStartOfDay(ClockConfig.ZONE).toInstant(), ClockConfig.ZONE);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aSeedItemHasNoChangesAndAnUnknownSince() throws Exception {
        JsonNode history = history("striped-tee");

        assertEquals("striped-tee", history.get("item").get("id").asString(), history.toString());
        assertEquals("CLEAN", history.get("item").get("status").asString(), history.toString());
        assertTrue(history.get("since").isNull(), history.toString());
        assertEquals(0, history.get("changes").size(), history.toString());
    }

    @Test
    void eachAcceptedPutAddsExactlyOneChangeDatedByTheServerClock() throws Exception {
        assertEquals(200, put("striped-tee", "IN_WASH").statusCode());
        JsonNode afterOne = history("striped-tee");
        assertEquals(1, afterOne.get("changes").size(), afterOne.toString());
        assertEquals("IN_WASH", afterOne.get("item").get("status").asString(), afterOne.toString());
        assertEquals(TODAY.toString(), afterOne.get("since").asString(), afterOne.toString());

        assertEquals(200, put("striped-tee", "CLEAN").statusCode());
        JsonNode afterTwo = history("striped-tee");

        assertEquals(List.of("CLEAN>IN_WASH@2026-12-01", "IN_WASH>CLEAN@2026-12-01"), changes(afterTwo));
        assertEquals("CLEAN", afterTwo.get("item").get("status").asString(), afterTwo.toString());
        assertEquals(TODAY.toString(), afterTwo.get("since").asString(), afterTwo.toString());
    }

    @Test
    void theHistoryOfOneItemHoldsOnlyItsOwnChanges() throws Exception {
        assertEquals(200, put("striped-tee", "IN_WASH").statusCode());

        JsonNode other = history("white-shirt");

        assertEquals(0, other.get("changes").size(), other.toString());
        assertTrue(other.get("since").isNull(), other.toString());
    }

    @Test
    void aRefusedPutAddsNothing() throws Exception {
        assertEquals(200, put("striped-tee", "IN_WASH").statusCode());
        JsonNode before = history("striped-tee");

        HttpResponse<String> refused = put("striped-tee", "ON_TRIP"); // IN_WASH may not go on a trip
        assertEquals(409, refused.statusCode(), refused.body());
        valid(ERROR, refused.body());
        HttpResponse<String> unknown = put("no-such-item", "IN_WASH");
        assertEquals(404, unknown.statusCode(), unknown.body());

        assertEquals(before, history("striped-tee"));
    }

    @Test
    void anUnknownItemIs404() throws Exception {
        HttpResponse<String> res = get("/items/no-such-item/history");

        assertEquals(404, res.statusCode(), res.body());
        valid(ERROR, res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains("no-such-item"), error.toString());
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static List<String> changes(JsonNode history) {
        return history.get("changes").valueStream()
                .map(c -> c.get("from").asString() + ">" + c.get("to").asString() + "@" + c.get("on").asString())
                .toList();
    }

    static void valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "violated: " + errors + " in " + body);
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> put(String id, String status) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/items/" + id + "/status"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"status\": \"" + status + "\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode history(String id) throws Exception {
        HttpResponse<String> res = get("/items/" + id + "/history");
        assertEquals(200, res.statusCode(), id + ": " + res.body());
        valid(HISTORY, res.body());
        return json.readTree(res.body());
    }
}
