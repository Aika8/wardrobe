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
import org.junit.jupiter.api.BeforeEach;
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
import wardrobe.domain.Day;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.history.StatusChange;
import wardrobe.domain.history.StatusHistory;

/**
 * {@code GET /stats/stuck} over real HTTP against the seed catalogue, with the server's clock fixed on one day and
 * changes recorded straight into the {@link StatusHistory} bean (not through the PUT): the seed's {@code blue-jeans}
 * (in the wash, no history) is in {@code sinceUnknown}; an item put into the wash 5 days ago is in {@code known}
 * with {@code days: 5} for {@code days=3} and not for {@code days=6}; the defaults are IN_WASH, 3 and today; bad
 * parameters are 400. Every body is checked against the contract. A fresh context per test.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class StuckApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema STUCK = schema("Stuck");
    static final Schema ERROR = schema("Error");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    /** The fixed "today" of the server in this test. */
    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    static final String WASHED = "striped-tee";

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

    @Autowired
    ItemCatalog catalog;

    @Autowired
    StatusHistory history;

    final HttpClient http = HttpClient.newHttpClient();

    /** striped-tee (CLEAN in the seed) went into the wash 5 days before today. */
    @BeforeEach
    void washedFiveDaysAgo() {
        ItemId id = new ItemId(WASHED);
        catalog.replace(catalog.find(id).orElseThrow().withStatus(ItemStatus.IN_WASH));
        history.record(new StatusChange(id, ItemStatus.CLEAN, ItemStatus.IN_WASH,
                new Day(TODAY.minusDays(5).toEpochDay())));
    }

    @Test
    void theDefaultsAreTheWashThreeDaysAndToday() throws Exception {
        JsonNode body = ok("/stats/stuck");
        assertEquals("IN_WASH", body.get("status").asString(), body.toString());
        assertEquals(3, body.get("days").asInt(), body.toString());
        assertEquals("2026-12-01", body.get("asOf").asString(), body.toString());
        assertEquals(List.of(WASHED), knownIds(body));
    }

    @Test
    void anItemWithoutHistoryIsSinceUnknownNotKnown() throws Exception {
        JsonNode body = ok("/stats/stuck?status=IN_WASH&days=3");
        List<String> unknown = new ArrayList<>();
        body.get("sinceUnknown").forEach(n -> unknown.add(n.get("id").asString()));
        assertTrue(unknown.contains("blue-jeans"), body.toString());
        assertTrue(!unknown.contains(WASHED), body.toString());
        assertTrue(!knownIds(body).contains("blue-jeans"), body.toString());
    }

    @Test
    void aKnownStartFiveDaysAgoCountsForThreeDaysButNotForSix() throws Exception {
        JsonNode three = ok("/stats/stuck?status=IN_WASH&days=3");
        assertEquals(List.of(WASHED), knownIds(three));
        JsonNode entry = three.get("known").get(0);
        assertEquals("2026-11-26", entry.get("since").asString(), entry.toString());
        assertEquals(5, entry.get("days").asInt(), entry.toString());
        assertEquals("IN_WASH", entry.get("item").get("status").asString(), entry.toString());

        JsonNode six = ok("/stats/stuck?status=IN_WASH&days=6");
        assertEquals(List.of(), knownIds(six));
        assertEquals(three.get("sinceUnknown"), six.get("sinceUnknown"), "the unknown list does not depend on days");
    }

    @Test
    void asOfMovesTheDayAskedAbout() throws Exception {
        JsonNode body = ok("/stats/stuck?days=6&asOf=2026-12-02");
        assertEquals("2026-12-02", body.get("asOf").asString(), body.toString());
        assertEquals(6, body.get("known").get(0).get("days").asInt(), body.toString());

        JsonNode before = ok("/stats/stuck?days=0&asOf=2026-11-25");
        assertEquals(List.of(), knownIds(before), "a start after asOf is not known: " + before);
    }

    @Test
    void anotherStatusOnlyListsItemsInIt() throws Exception {
        JsonNode body = ok("/stats/stuck?status=IN_REPAIR&days=0");
        assertEquals("IN_REPAIR", body.get("status").asString(), body.toString());
        assertEquals(List.of(), knownIds(body));
        body.get("sinceUnknown").forEach(n -> assertEquals("IN_REPAIR", n.get("status").asString(), body.toString()));
    }

    @Test
    void badParametersAre400NamingTheParameter() throws Exception {
        for (String query : List.of("status=DIRTY", "status=in_wash", "status=", "days=-1", "days=three",
                "days=1.5", "days=", "asOf=2026-02-30", "asOf=tomorrow", "asOf=")) {
            JsonNode error = error("/stats/stuck?" + query);
            String name = query.substring(0, query.indexOf('='));
            assertTrue(error.get("message").asString().contains(name), query + ": " + error);
        }
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static List<String> knownIds(JsonNode body) {
        List<String> out = new ArrayList<>();
        body.get("known").forEach(n -> out.add(n.get("item").get("id").asString()));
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

    JsonNode ok(String path) throws Exception {
        HttpResponse<String> res = get(path);
        assertEquals(200, res.statusCode(), path + ": " + res.body());
        valid(STUCK, res.body());
        return json.readTree(res.body());
    }

    JsonNode error(String path) throws Exception {
        HttpResponse<String> res = get(path);
        assertEquals(400, res.statusCode(), path + ": " + res.body());
        valid(ERROR, res.body());
        JsonNode error = json.readTree(res.body());
        assertEquals("BAD_REQUEST", error.get("code").asString(), error.toString());
        return error;
    }
}
