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
import wardrobe.domain.wear.Price;
import wardrobe.domain.wear.PriceBook;
import wardrobe.domain.wear.WearEvent;
import wardrobe.domain.wear.WearLog;

/**
 * {@code GET /stats/cost-per-wear} over real HTTP against invented items (no photos, no brands), prices set through
 * the {@link PriceBook} and wears added to the {@link WearLog}, with the server's clock fixed on one day: wears are
 * distinct days up to {@code to}, the cost per wear is the price over them in whole tenge, and an unknown price or a
 * never-worn item gives {@code perWear: null}. Every body is checked against the contract ({@code api/openapi.yaml}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CostPerWearApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema COST = schema("CostPerWear");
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

    @Autowired
    PriceBook prices;

    final HttpClient http = HttpClient.newHttpClient();

    /**
     * grey-tee 10 000 ₸: 11-10 twice (one day), 11-20, 11-28 → 3 days. blue-jeans 5 000 ₸: 11-10, 11-20 → 2 days.
     * white-sneakers: no price, worn 10-01. never-worn-skirt 8 000 ₸: never worn. An unknown id is ignored.
     */
    @BeforeEach
    void pricesAndWears() {
        prices.set(new ItemId("grey-tee"), new Price(10_000));
        prices.set(new ItemId("blue-jeans"), new Price(5_000));
        prices.set(new ItemId("never-worn-skirt"), new Price(8_000));
        wearLog.add(wear("2026-11-10", "grey-tee", "blue-jeans"));
        wearLog.add(wear("2026-11-10", "grey-tee"));
        wearLog.add(wear("2026-11-20", "blue-jeans", "grey-tee"));
        wearLog.add(wear("2026-11-28", "grey-tee", "not-in-the-catalogue"));
        wearLog.add(wear("2026-10-01", "white-sneakers"));
    }

    @Test
    void tenThousandWornOnThreeDaysIsThreeThousandThreeHundredThirtyThree() throws Exception {
        JsonNode body = ok("/stats/cost-per-wear");
        assertEquals("2026-12-01", body.get("to").asString(), "to defaults to today: " + body);
        assertEquals(List.of("grey-tee", "blue-jeans", "white-sneakers", "never-worn-skirt"), ids(body));

        JsonNode tee = entry(body, "grey-tee");
        assertEquals(10_000, tee.get("tenge").asLong(), tee.toString());
        assertEquals(3, tee.get("timesWorn").asInt(), "two events on 11-10 count once: " + tee);
        assertTrue(tee.get("perWear").isIntegralNumber(), "a whole number: " + tee);
        assertEquals(3_333, tee.get("perWear").asLong(), tee.toString());

        JsonNode jeans = entry(body, "blue-jeans");
        assertEquals(2, jeans.get("timesWorn").asInt(), "items of every status count: " + jeans);
        assertEquals(2_500, jeans.get("perWear").asLong(), jeans.toString());
    }

    @Test
    void wornTwiceOnOneDayCountsOnce() throws Exception {
        JsonNode tee = entry(ok("/stats/cost-per-wear?to=2026-11-10"), "grey-tee");
        assertEquals(1, tee.get("timesWorn").asInt(), tee.toString());
        assertEquals(10_000, tee.get("perWear").asLong(), tee.toString());
    }

    @Test
    void noPriceIsNullNotZero() throws Exception {
        JsonNode sneakers = entry(ok("/stats/cost-per-wear"), "white-sneakers");
        assertTrue(sneakers.has("tenge") && sneakers.get("tenge").isNull(), sneakers.toString());
        assertEquals(1, sneakers.get("timesWorn").asInt(), sneakers.toString());
        assertTrue(sneakers.has("perWear") && sneakers.get("perWear").isNull(), sneakers.toString());
    }

    @Test
    void neverWornIsNullNotThePrice() throws Exception {
        JsonNode skirt = entry(ok("/stats/cost-per-wear"), "never-worn-skirt");
        assertEquals(8_000, skirt.get("tenge").asLong(), skirt.toString());
        assertEquals(0, skirt.get("timesWorn").asInt(), skirt.toString());
        assertTrue(skirt.has("perWear") && skirt.get("perWear").isNull(), skirt.toString());
    }

    @Test
    void toCutsTheWearsCounted() throws Exception {
        JsonNode body = ok("/stats/cost-per-wear?to=2026-11-20");
        assertEquals("2026-11-20", body.get("to").asString(), body.toString());
        JsonNode tee = entry(body, "grey-tee");
        assertEquals(2, tee.get("timesWorn").asInt(), "11-28 is after to: " + tee);
        assertEquals(5_000, tee.get("perWear").asLong(), tee.toString());
        assertTrue(entry(ok("/stats/cost-per-wear?to=2026-11-09"), "grey-tee").get("perWear").isNull());
    }

    @Test
    void aBadToIs400() throws Exception {
        for (String to : List.of("yesterday", "2026-02-30", "2026-1-5", "")) {
            HttpResponse<String> res = get("/stats/cost-per-wear?to=" + to);
            assertEquals(400, res.statusCode(), to + ": " + res.body());
            valid(ERROR, res.body());
            JsonNode error = json.readTree(res.body());
            assertEquals("BAD_REQUEST", error.get("code").asString(), error.toString());
            assertTrue(error.get("message").asString().contains("to"), error.toString());
        }
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static WearEvent wear(String on, String... ids) {
        return new WearEvent(Day.parse(on), List.of(ids).stream().map(ItemId::new).toList());
    }

    static List<String> ids(JsonNode body) {
        List<String> out = new ArrayList<>();
        body.get("items").forEach(n -> out.add(n.get("itemId").asString()));
        return out;
    }

    static JsonNode entry(JsonNode body, String id) {
        for (JsonNode n : body.get("items")) {
            if (n.get("itemId").asString().equals(id)) {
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
        valid(COST, res.body());
        return json.readTree(res.body());
    }
}
