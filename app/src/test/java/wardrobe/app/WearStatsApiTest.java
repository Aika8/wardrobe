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
import java.util.Set;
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
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.Colour;
import wardrobe.domain.Day;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.wear.WearEvent;
import wardrobe.domain.wear.WearLog;

/**
 * {@code GET /stats/wear} over real HTTP against invented items (no photos, no brands) and invented wears added
 * straight to the {@link WearLog}, with the server's clock fixed on one day: wears are distinct days, the last of
 * them and the gap to the period's end are reported, a never-worn item has nulls, {@code from}/{@code to} cut the
 * period, {@code to} defaults to today; a bad date or {@code from} after {@code to} is 400. Every body is checked
 * against the contract ({@code api/openapi.yaml}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class WearStatsApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema STATS = schema("WearStats");
    static final Schema ERROR = schema("Error");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    /** The fixed "today" of the server in this test. */
    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    static Item item(String id, ItemType type, ItemStatus status) {
        return new Item(new ItemId(id), "Invented " + id, type, Colour.GREY, Pattern.PLAIN, Fabric.COTTON,
                Set.of(Season.values()), Formality.CASUAL, status);
    }

    /** Catalogue order is the order of the answer. */
    static final List<Item> ITEMS = List.of(
            item("grey-tee", ItemType.TOP, ItemStatus.CLEAN),
            item("blue-jeans", ItemType.BOTTOM, ItemStatus.IN_WASH),
            item("white-sneakers", ItemType.SHOES, ItemStatus.CLEAN),
            item("never-worn-skirt", ItemType.BOTTOM, ItemStatus.CLEAN));

    @TestConfiguration
    static class Fixed {
        @Bean
        @Primary
        ItemCatalog inventedCatalog() {
            return new InMemoryItemCatalog(ITEMS);
        }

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
     * grey-tee: 2026-11-10 twice (one day), 11-20, 11-28 → 3 days, last 11-28. blue-jeans: 11-10, 11-20 → 2 days.
     * white-sneakers: 10-01 only (outside a November period). never-worn-skirt: nothing. An unknown id is ignored.
     */
    @BeforeEach
    void wears() {
        wearLog.add(wear("2026-11-10", "grey-tee", "blue-jeans"));
        wearLog.add(wear("2026-11-10", "grey-tee"));
        wearLog.add(wear("2026-11-20", "blue-jeans", "grey-tee"));
        wearLog.add(wear("2026-11-28", "grey-tee", "not-in-the-catalogue"));
        wearLog.add(wear("2026-10-01", "white-sneakers"));
    }

    @Test
    void withoutParametersThePeriodIsEverythingUpToToday() throws Exception {
        JsonNode body = ok("/stats/wear");
        assertTrue(body.get("from").isNull(), body.toString());
        assertEquals("2026-12-01", body.get("to").asString(), body.toString());
        assertEquals(List.of("grey-tee", "blue-jeans", "white-sneakers", "never-worn-skirt"), ids(body));

        JsonNode tee = entry(body, "grey-tee");
        assertEquals(3, tee.get("timesWorn").asInt(), "two events on 11-10 count once: " + tee);
        assertEquals("2026-11-28", tee.get("lastWorn").asString(), tee.toString());
        assertEquals(3, tee.get("daysSinceLastWorn").asInt(), tee.toString());
        assertEquals("CLEAN", tee.get("item").get("status").asString(), tee.toString());

        JsonNode jeans = entry(body, "blue-jeans");
        assertEquals(2, jeans.get("timesWorn").asInt(), "items of every status count: " + jeans);
        assertEquals("2026-11-20", jeans.get("lastWorn").asString(), jeans.toString());
        assertEquals(11, jeans.get("daysSinceLastWorn").asInt(), jeans.toString());

        JsonNode sneakers = entry(body, "white-sneakers");
        assertEquals(1, sneakers.get("timesWorn").asInt(), sneakers.toString());
        assertEquals(61, sneakers.get("daysSinceLastWorn").asInt(), sneakers.toString());
    }

    @Test
    void aNeverWornItemHasZeroAndNulls() throws Exception {
        JsonNode skirt = entry(ok("/stats/wear"), "never-worn-skirt");
        assertEquals(0, skirt.get("timesWorn").asInt(), skirt.toString());
        assertTrue(skirt.has("lastWorn") && skirt.get("lastWorn").isNull(), skirt.toString());
        assertTrue(skirt.has("daysSinceLastWorn") && skirt.get("daysSinceLastWorn").isNull(), skirt.toString());
    }

    @Test
    void thePeriodFilterCountsOnlyDaysInsideIt() throws Exception {
        JsonNode body = ok("/stats/wear?from=2026-11-10&to=2026-11-20");
        assertEquals("2026-11-10", body.get("from").asString(), body.toString());
        assertEquals("2026-11-20", body.get("to").asString(), body.toString());

        JsonNode tee = entry(body, "grey-tee");
        assertEquals(2, tee.get("timesWorn").asInt(), "both ends inclusive, 11-28 outside: " + tee);
        assertEquals("2026-11-20", tee.get("lastWorn").asString(), tee.toString());
        assertEquals(0, tee.get("daysSinceLastWorn").asInt(), tee.toString());

        JsonNode sneakers = entry(body, "white-sneakers");
        assertEquals(0, sneakers.get("timesWorn").asInt(), "worn before the period: " + sneakers);
        assertTrue(sneakers.get("lastWorn").isNull(), sneakers.toString());
    }

    @Test
    void onlyFromRunsToToday() throws Exception {
        JsonNode body = ok("/stats/wear?from=2026-11-21");
        assertEquals("2026-12-01", body.get("to").asString(), body.toString());
        assertEquals(1, entry(body, "grey-tee").get("timesWorn").asInt(), body.toString());
        assertEquals(0, entry(body, "blue-jeans").get("timesWorn").asInt(), body.toString());
    }

    @Test
    void aSingleDayPeriodIsAllowed() throws Exception {
        JsonNode body = ok("/stats/wear?from=2026-11-10&to=2026-11-10");
        assertEquals(1, entry(body, "grey-tee").get("timesWorn").asInt(), body.toString());
    }

    @Test
    void fromAfterToIs400() throws Exception {
        JsonNode error = error("/stats/wear?from=2026-11-21&to=2026-11-20");
        assertTrue(error.get("message").asString().contains("from"), error.toString());
    }

    @Test
    void badDatesAre400NamingTheParameter() throws Exception {
        for (String query : List.of("from=yesterday", "from=2026-02-30", "to=2026-1-5", "to=2026-13-01", "to=")) {
            JsonNode error = error("/stats/wear?" + query);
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

    static JsonNode entry(JsonNode body, String id) {
        for (JsonNode n : body.get("items")) {
            if (n.get("item").get("id").asString().equals(id)) {
                return n;
            }
        }
        throw new AssertionError("no entry for " + id + " in " + body);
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
        valid(STATS, res.body());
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
