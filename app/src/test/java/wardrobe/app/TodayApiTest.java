package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.Season.AUTUMN;
import static wardrobe.domain.Season.SPRING;
import static wardrobe.domain.Season.WINTER;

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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.wear.WearEvent;
import wardrobe.domain.wear.WearLog;

/**
 * {@code GET /outfits/today} over real HTTP against invented winter office items (no photos, no brands), with the
 * server's clock fixed on one day: at most {@link Suggest#TODAY_LIMIT} suggestions, an outfit worn yesterday is not
 * suggested again, one worn 8 days back may be; a missing occasion is 400; a hot day for a wool-only wardrobe gives no
 * suggestions but the rejections. Every body is checked against the contract ({@code api/openapi.yaml}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TodayApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema RESULT = schema("SuggestResult");
    static final Schema ERROR = schema("Error");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    /** The fixed "today" of the server in this test. */
    static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    static final String WINTER_OFFICE = "/outfits/today?occasion=OFFICE&celsius=-4&snow=true";

    static Item item(String id, ItemType type, Colour colour, Fabric fabric, Set<Season> seasons) {
        return new Item(new ItemId(id), "Invented " + id, type, colour, Pattern.PLAIN, fabric, seasons,
                Formality.BUSINESS, ItemStatus.CLEAN);
    }

    static final Set<Season> COLD = Set.of(AUTUMN, WINTER, SPRING);

    /** Invented items: two tops, two trousers, one pair of winter boots, one coat — all wool or leather. */
    static final List<Item> ITEMS = List.of(
            item("grey-wool-jumper", ItemType.TOP, Colour.GREY, Fabric.WOOL, COLD),
            item("white-wool-jumper", ItemType.TOP, Colour.WHITE, Fabric.WOOL, COLD),
            item("navy-wool-trousers", ItemType.BOTTOM, Colour.NAVY, Fabric.WOOL, COLD),
            item("black-wool-trousers", ItemType.BOTTOM, Colour.BLACK, Fabric.WOOL, COLD),
            item("black-winter-boots", ItemType.SHOES, Colour.BLACK, Fabric.LEATHER, Set.of(AUTUMN, WINTER)),
            item("camel-wool-coat", ItemType.OUTERWEAR, Colour.BEIGE, Fabric.WOOL, Set.of(AUTUMN, WINTER)));

    @TestConfiguration
    static class WinterOffice {
        @Bean
        @Primary
        ItemCatalog winterOfficeCatalog() {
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

    @Test
    void aWinterOfficeDayGetsAtMostThreeSuggestions() throws Exception {
        JsonNode body = ok(WINTER_OFFICE);
        JsonNode suggestions = body.get("suggestions");
        assertFalse(suggestions.isEmpty(), body.toString());
        assertTrue(suggestions.size() <= Suggest.TODAY_LIMIT, body.toString());
        assertTrue(suggestions.size() >= 2, "at least two outfits fit: " + body);
        for (JsonNode s : suggestions) {
            assertTrue(ids(s).contains("black-winter-boots"), s.toString());
            assertTrue(ids(s).contains("camel-wool-coat"), s.toString());
        }
    }

    @Test
    void anOutfitWornYesterdayIsNotSuggestedAgain() throws Exception {
        Set<String> first = ids(ok(WINTER_OFFICE).get("suggestions").get(0));
        wearLog.add(wear(first, TODAY.minusDays(1)));

        JsonNode again = ok(WINTER_OFFICE);
        for (JsonNode s : again.get("suggestions")) {
            assertFalse(ids(s).equals(first), "worn yesterday, suggested again: " + again);
        }
    }

    @Test
    void anOutfitWornEightDaysBackMayBeSuggestedAgain() throws Exception {
        Set<String> first = ids(ok(WINTER_OFFICE).get("suggestions").get(0));
        wearLog.add(wear(first, TODAY.minusDays(8)));

        JsonNode again = ok(WINTER_OFFICE);
        List<Set<String>> outfits = new ArrayList<>();
        again.get("suggestions").forEach(s -> outfits.add(ids(s)));
        assertTrue(outfits.contains(first), "worn 8 days back, so it may come back: " + again);
    }

    @Test
    void aMissingOccasionIs400() throws Exception {
        JsonNode error = error("/outfits/today?celsius=-4&snow=true", 400);
        assertEquals("BAD_REQUEST", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains("occasion"), error.toString());
    }

    @Test
    void aHotDayForAWoolWardrobeGivesNoSuggestionsButRejections() throws Exception {
        JsonNode body = ok("/outfits/today?occasion=OFFICE&celsius=32");
        assertTrue(body.get("suggestions").isEmpty(), body.toString());
        assertFalse(body.get("rejections").isEmpty(), body.toString());
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static WearEvent wear(Set<String> ids, LocalDate on) {
        return new WearEvent(new Day(on.toEpochDay()), ids.stream().sorted().map(ItemId::new).toList());
    }

    static Set<String> ids(JsonNode suggestion) {
        Set<String> out = new HashSet<>();
        suggestion.get("items").forEach(n -> out.add(n.get("id").asString()));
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
        valid(RESULT, res.body());
        return json.readTree(res.body());
    }

    JsonNode error(String path, int status) throws Exception {
        HttpResponse<String> res = get(path);
        assertEquals(status, res.statusCode(), path + ": " + res.body());
        valid(ERROR, res.body());
        return json.readTree(res.body());
    }
}
