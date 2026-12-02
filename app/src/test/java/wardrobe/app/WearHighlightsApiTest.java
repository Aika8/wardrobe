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
import wardrobe.domain.ItemId;
import wardrobe.domain.wear.WearEvent;
import wardrobe.domain.wear.WearLog;

/**
 * {@code GET /stats/forgotten} and {@code GET /stats/most-worn} over real HTTP against the seed catalogue (invented
 * items: white-shirt, navy-trousers, blue-jeans IN_WASH, striped-tee, beige-coat IN_REPAIR, green-dress ON_TRIP,
 * white-sneakers), with invented wears added straight to the {@link WearLog} and the server's clock fixed on one day.
 * The order of the answers is the domain's ({@code WearStats}); every body is checked against the contract.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WearHighlightsApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema FORGOTTEN = schema("ForgottenItems");
    static final Schema MOST_WORN = schema("MostWorn");
    static final Schema ERROR = schema("Error");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    /** The fixed "today" of the server in this test. */
    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @TestConfiguration
    static class Fixed {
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
    WearLog wearLog;

    final HttpClient http = HttpClient.newHttpClient();

    /**
     * white-shirt 10-01 (61 days before today), navy-trousers 10-15 (47), blue-jeans 10-20 (42, but in the wash),
     * white-sneakers 11-28 (3). striped-tee is clean and never worn; beige-coat and green-dress are never worn and
     * not clean.
     */
    @BeforeEach
    void wears() {
        wearLog.add(wear("2026-10-01", "white-shirt"));
        wearLog.add(wear("2026-10-15", "navy-trousers"));
        wearLog.add(wear("2026-10-20", "blue-jeans"));
        wearLog.add(wear("2026-11-28", "white-sneakers"));
    }

    // --- /stats/forgotten -------------------------------------------------------------------------------------

    @Test
    void forgottenDefaultsToThirtyDaysUpToToday() throws Exception {
        JsonNode body = forgotten("/stats/forgotten");
        assertEquals("2026-12-01", body.get("to").asString(), body.toString());
        assertEquals(30, body.get("days").asInt(), body.toString());
        assertEquals(List.of("striped-tee", "white-shirt", "navy-trousers"), ids(body),
                "never worn first, then the longest unworn; blue-jeans is in the wash, white-sneakers recent");

        JsonNode shirt = body.get("items").get(1);
        assertEquals(1, shirt.get("timesWorn").asInt(), shirt.toString());
        assertEquals("2026-10-01", shirt.get("lastWorn").asString(), shirt.toString());
        assertEquals(61, shirt.get("daysSinceLastWorn").asInt(), shirt.toString());

        JsonNode tee = body.get("items").get(0);
        assertEquals(0, tee.get("timesWorn").asInt(), tee.toString());
        assertTrue(tee.get("lastWorn").isNull() && tee.get("daysSinceLastWorn").isNull(), tee.toString());
    }

    @Test
    void anItemInTheWashIsNeverForgotten() throws Exception {
        assertTrue(!ids(forgotten("/stats/forgotten?days=0")).contains("blue-jeans"));
        assertEquals(List.of("striped-tee", "white-shirt", "navy-trousers", "white-sneakers"),
                ids(forgotten("/stats/forgotten?days=0")), "days=0: every clean item, worn or not");
    }

    @Test
    void theThresholdAndTheDayAreTheCallers() throws Exception {
        assertEquals(List.of("striped-tee", "white-shirt"), ids(forgotten("/stats/forgotten?days=50")));

        JsonNode body = forgotten("/stats/forgotten?days=10&to=2026-10-31");
        assertEquals("2026-10-31", body.get("to").asString(), body.toString());
        assertEquals(10, body.get("days").asInt(), body.toString());
        assertEquals(List.of("striped-tee", "white-sneakers", "white-shirt", "navy-trousers"), ids(body),
                "white-sneakers' wear is after to, so it is never worn; never-worn in catalogue order");
    }

    @Test
    void badForgottenParametersAre400NamingThem() throws Exception {
        for (String query : List.of("days=-1", "days=abc", "days=1.5", "days=", "days=99999999999",
                "to=2026-02-30", "to=today", "to=")) {
            JsonNode error = error("/stats/forgotten?" + query);
            String name = query.substring(0, query.indexOf('='));
            assertTrue(error.get("message").asString().contains(name), query + ": " + error);
        }
    }

    // --- /stats/most-worn -------------------------------------------------------------------------------------

    @Test
    void mostWornPerTypeInEnumOrderTieToTheLaterDay() throws Exception {
        JsonNode body = mostWorn("/stats/most-worn");
        assertEquals("2026-12-01", body.get("to").asString(), body.toString());
        assertEquals(List.of("TOP", "BOTTOM", "SHOES"), types(body), "types with no wear are left out");
        assertEquals(List.of("white-shirt", "blue-jeans", "white-sneakers"), typeItems(body),
                "navy-trousers and blue-jeans are worn once each; blue-jeans later, though later in the catalogue");

        JsonNode jeans = body.get("types").get(1).get("item");
        assertEquals("IN_WASH", jeans.get("item").get("status").asString(), "items of every status count");
        assertEquals(1, jeans.get("timesWorn").asInt(), jeans.toString());
        assertEquals("2026-10-20", jeans.get("lastWorn").asString(), jeans.toString());
    }

    @Test
    void mostWornCountsOnlyThePeriod() throws Exception {
        JsonNode body = mostWorn("/stats/most-worn?from=2026-10-02&to=2026-10-17");
        assertEquals("2026-10-17", body.get("to").asString(), body.toString());
        assertEquals(List.of("BOTTOM"), types(body), body.toString());
        assertEquals(List.of("navy-trousers"), typeItems(body), body.toString());
        assertEquals(2, body.get("types").get(0).get("item").get("daysSinceLastWorn").asInt(), body.toString());

        assertEquals(List.of(), types(mostWorn("/stats/most-worn?to=2026-09-30")), "nothing worn yet");
    }

    @Test
    void mostWornRepeatedDayCountsOnceAndMoreDaysWin() throws Exception {
        wearLog.add(wear("2026-10-15", "navy-trousers"));
        assertEquals("blue-jeans", typeItems(mostWorn("/stats/most-worn")).get(1), "the same day counts once");

        wearLog.add(wear("2026-10-16", "navy-trousers"));
        JsonNode body = mostWorn("/stats/most-worn");
        assertEquals("navy-trousers", typeItems(body).get(1), body.toString());
        assertEquals(2, body.get("types").get(1).get("item").get("timesWorn").asInt(), body.toString());
    }

    @Test
    void badMostWornParametersAre400() throws Exception {
        JsonNode reversed = error("/stats/most-worn?from=2026-11-21&to=2026-11-20");
        assertTrue(reversed.get("message").asString().contains("from"), reversed.toString());
        for (String query : List.of("from=yesterday", "from=2026-02-30", "to=2026-1-5", "to=")) {
            JsonNode error = error("/stats/most-worn?" + query);
            String name = query.substring(0, query.indexOf('='));
            assertTrue(error.get("message").asString().contains(name), query + ": " + error);
        }
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static WearEvent wear(String on, String... ids) {
        return new WearEvent(Day.parse(on), List.of(ids).stream().map(ItemId::new).toList());
    }

    static List<String> ids(JsonNode body) {
        List<String> out = new ArrayList<>();
        body.get("items").forEach(n -> out.add(n.get("item").get("id").asString()));
        return out;
    }

    static List<String> types(JsonNode body) {
        List<String> out = new ArrayList<>();
        body.get("types").forEach(n -> out.add(n.get("type").asString()));
        return out;
    }

    static List<String> typeItems(JsonNode body) {
        List<String> out = new ArrayList<>();
        body.get("types").forEach(n -> out.add(n.get("item").get("item").get("id").asString()));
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

    JsonNode ok(String path, Schema schema) throws Exception {
        HttpResponse<String> res = get(path);
        assertEquals(200, res.statusCode(), path + ": " + res.body());
        valid(schema, res.body());
        return json.readTree(res.body());
    }

    JsonNode forgotten(String path) throws Exception {
        return ok(path, FORGOTTEN);
    }

    JsonNode mostWorn(String path) throws Exception {
        return ok(path, MOST_WORN);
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
