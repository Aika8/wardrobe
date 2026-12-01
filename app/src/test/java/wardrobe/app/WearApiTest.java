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
import java.util.ArrayList;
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
 * {@code POST /wear} and {@code GET /wear} over real HTTP against the seed catalogue, with the server's clock fixed on
 * one day: a log with a day and one without (today), the log read back whole and between two days; a day after today,
 * an empty list, an id twice, a bad day and an unreadable body are 400, an unknown id is 404, and none of them logs
 * anything. Every body is checked against the contract ({@code api/openapi.yaml}). A fresh context per test, so the
 * wear log starts empty each time.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WearApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema EVENT = schema("WearEvent");
    static final Schema ERROR = schema("Error");
    static final Schema REQUEST = schema("WearRequest");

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
    void aWearWithADayIsLoggedAsSent() throws Exception {
        JsonNode event = created("{\"on\": \"2026-11-26\", \"items\": [\"white-shirt\", \"navy-trousers\"]}");

        assertEquals("2026-11-26", event.get("on").asString(), event.toString());
        assertEquals(List.of("white-shirt", "navy-trousers"), ids(event));
        JsonNode log = list("/wear");
        assertEquals(1, log.size(), log.toString());
        assertEquals(event, log.get(0));
    }

    @Test
    void aWearWithoutADayIsLoggedToday() throws Exception {
        JsonNode event = created("{\"items\": [\"blue-jeans\", \"striped-tee\"]}");

        assertEquals(TODAY.toString(), event.get("on").asString(), event.toString());
        assertEquals(List.of("blue-jeans", "striped-tee"), ids(event));
    }

    @Test
    void theLogIsReadInTheOrderLoggedAndBetweenTwoDays() throws Exception {
        created("{\"on\": \"2026-11-28\", \"items\": [\"green-dress\"]}");
        created("{\"on\": \"2026-11-20\", \"items\": [\"white-shirt\"]}");
        created("{\"on\": \"2026-11-25\", \"items\": [\"blue-jeans\"]}");
        created("{\"items\": [\"white-sneakers\"]}");

        assertEquals(List.of("2026-11-28", "2026-11-20", "2026-11-25", "2026-12-01"), days(list("/wear")));
        assertEquals(List.of("2026-11-28", "2026-11-25"), days(list("/wear?from=2026-11-25&to=2026-11-28")));
        assertEquals(List.of("2026-11-28", "2026-11-25", "2026-12-01"), days(list("/wear?from=2026-11-25")));
        assertEquals(List.of("2026-11-20", "2026-11-25"), days(list("/wear?to=2026-11-25")));
        assertEquals(List.of("2026-11-20"), days(list("/wear?from=2026-11-20&to=2026-11-20")));
        assertEquals(List.of(), days(list("/wear?from=2026-11-21&to=2026-11-24")));
    }

    @Test
    void aDayAfterTodayIs400AndLogsNothing() throws Exception {
        JsonNode error = refused("{\"on\": \"2026-12-02\", \"items\": [\"white-shirt\"]}", 400);

        assertEquals("BAD_REQUEST", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains("2026-12-02"), error.toString());
        assertEquals(0, list("/wear").size());
    }

    @Test
    void anUnknownItemIs404AndLogsNothing() throws Exception {
        created("{\"on\": \"2026-11-26\", \"items\": [\"white-shirt\"]}");
        JsonNode before = list("/wear");

        JsonNode error = refused("{\"items\": [\"navy-trousers\", \"no-such-item\"]}", 404);

        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains("no-such-item"), error.toString());
        assertEquals(before, list("/wear"));
    }

    @Test
    void anEmptyListAnIdTwiceABlankIdABadDayOrAnUnreadableBodyIs400AndLogsNothing() throws Exception {
        List<String> bodies = List.of(
                "{\"items\": []}",
                "{\"on\": \"2026-11-26\"}",
                "{\"items\": [\"white-shirt\", \"white-shirt\"]}",
                "{\"items\": [\"white-shirt\", \" \"]}",
                "{\"on\": \"2026-11-31\", \"items\": [\"white-shirt\"]}",
                "{\"on\": \"26.11.2026\", \"items\": [\"white-shirt\"]}",
                "not json");
        for (String body : bodies) {
            JsonNode error = refused(body, 400);
            assertEquals("BAD_REQUEST", error.get("code").asString(), body + " → " + error);
        }
        assertEquals(0, list("/wear").size());
    }

    @Test
    void aBadDayOrAReversedPeriodInTheQueryIs400() throws Exception {
        for (String path : List.of("/wear?from=2026-13-01", "/wear?to=yesterday",
                "/wear?from=2026-11-28&to=2026-11-25")) {
            HttpResponse<String> res = get(path);
            assertEquals(400, res.statusCode(), path + ": " + res.body());
            valid(ERROR, res.body());
            assertEquals("BAD_REQUEST", json.readTree(res.body()).get("code").asString(), res.body());
        }
    }

    @Test
    void theRequestsInThisTestMatchTheContract() {
        valid(REQUEST, "{\"on\": \"2026-11-26\", \"items\": [\"white-shirt\", \"navy-trousers\"]}");
        valid(REQUEST, "{\"items\": [\"blue-jeans\"]}");
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static List<String> ids(JsonNode event) {
        List<String> out = new ArrayList<>();
        event.get("items").forEach(n -> out.add(n.asString()));
        return out;
    }

    static List<String> days(JsonNode events) {
        List<String> out = new ArrayList<>();
        events.forEach(e -> out.add(e.get("on").asString()));
        return out;
    }

    static void valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "violated: " + errors + " in " + body);
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/wear"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode created(String body) throws Exception {
        HttpResponse<String> res = post(body);
        assertEquals(201, res.statusCode(), body + ": " + res.body());
        valid(EVENT, res.body());
        return json.readTree(res.body());
    }

    JsonNode refused(String body, int status) throws Exception {
        HttpResponse<String> res = post(body);
        assertEquals(status, res.statusCode(), body + ": " + res.body());
        valid(ERROR, res.body());
        return json.readTree(res.body());
    }

    JsonNode list(String path) throws Exception {
        HttpResponse<String> res = get(path);
        assertEquals(200, res.statusCode(), path + ": " + res.body());
        JsonNode events = json.readTree(res.body());
        assertTrue(events.isArray(), res.body());
        events.forEach(e -> valid(EVENT, e.toString()));
        return events;
    }
}
