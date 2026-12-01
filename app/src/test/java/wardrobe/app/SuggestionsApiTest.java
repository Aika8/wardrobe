package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static wardrobe.domain.Season.AUTUMN;
import static wardrobe.domain.Season.SPRING;
import static wardrobe.domain.Season.SUMMER;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.app.catalog.InMemoryItemCatalog;
import wardrobe.domain.Colour;
import wardrobe.domain.Fabric;
import wardrobe.domain.Formality;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemId;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.ItemType;
import wardrobe.domain.Pattern;
import wardrobe.domain.Season;
import wardrobe.domain.occasion.Occasion;
import wardrobe.domain.occasion.OccasionVerdict;
import wardrobe.domain.outfit.Explain;
import wardrobe.domain.outfit.WhyLine;
import wardrobe.domain.outfit.rule.WholeVerdict;
import wardrobe.domain.suggest.CheckLine;
import wardrobe.domain.suggest.RankCriterion;
import wardrobe.domain.suggest.Rejection;
import wardrobe.domain.suggest.RepeatVerdict;
import wardrobe.domain.suggest.ScoreLine;
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.suggest.SuggestRequest;
import wardrobe.domain.suggest.SuggestResult;
import wardrobe.domain.suggest.Suggestion;
import wardrobe.domain.weather.Weather;
import wardrobe.domain.weather.WeatherVerdict;

/**
 * {@code GET /outfits/suggestions} and {@code GET /items/{id}/outfits} over real HTTP against twelve invented items
 * (no photos, no brands): every answer is the domain's own ({@link Suggest#standard()}, no repeat context), with the
 * {@code why} lines of {@link Explain}; every body is checked against the contract ({@code api/openapi.yaml}). Errors:
 * 400 for each bad parameter, 404 for an unknown id, 409 for an item that is not clean. And every code the domain can
 * put into a check or score line is accepted by the contract. Read-only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SuggestionsApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema RESULT = schema("SuggestResult");
    static final Schema ERROR = schema("Error");
    static final Schema CHECK_LINE = schema("CheckLine");
    static final Schema SCORE_LINE = schema("ScoreLine");
    static final Schema REJECTION = schema("Rejection");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    static Item item(String id, ItemType type, Colour colour, Pattern pattern, Fabric fabric, Set<Season> seasons,
                     Formality formality, ItemStatus status) {
        return new Item(new ItemId(id), "Invented " + id, type, colour, pattern, fabric, seasons, formality, status);
    }

    static final Set<Season> ALL = Set.of(SPRING, SUMMER, AUTUMN, WINTER);

    /**
     * Twelve invented items. The best outfit is the business one: shirt, trousers, loafers and the dotted scarf earn
     * every criterion (same formality, at most one accent, a common season, one statement pattern).
     */
    static final List<Item> ITEMS = List.of(
            item("white-shirt", ItemType.TOP, Colour.WHITE, Pattern.PLAIN, Fabric.COTTON, Set.of(SPRING, SUMMER, AUTUMN),
                    Formality.BUSINESS, ItemStatus.CLEAN),
            item("navy-trousers", ItemType.BOTTOM, Colour.NAVY, Pattern.PLAIN, Fabric.WOOL, Set.of(SPRING, AUTUMN, WINTER),
                    Formality.BUSINESS, ItemStatus.CLEAN),
            item("black-loafers", ItemType.SHOES, Colour.BLACK, Pattern.PLAIN, Fabric.LEATHER, ALL,
                    Formality.BUSINESS, ItemStatus.CLEAN),
            item("dotted-scarf", ItemType.ACCESSORY, Colour.NAVY, Pattern.DOTTED, Fabric.SILK, ALL,
                    Formality.BUSINESS, ItemStatus.CLEAN),
            item("striped-tee", ItemType.TOP, Colour.WHITE, Pattern.STRIPED, Fabric.COTTON, Set.of(SUMMER),
                    Formality.CASUAL, ItemStatus.CLEAN),
            item("blue-jeans", ItemType.BOTTOM, Colour.BLUE, Pattern.PLAIN, Fabric.DENIM, ALL,
                    Formality.CASUAL, ItemStatus.CLEAN),
            item("white-sneakers", ItemType.SHOES, Colour.WHITE, Pattern.PLAIN, Fabric.LEATHER,
                    Set.of(SPRING, SUMMER, AUTUMN), Formality.CASUAL, ItemStatus.CLEAN),
            item("grey-coat", ItemType.OUTERWEAR, Colour.GREY, Pattern.PLAIN, Fabric.WOOL, Set.of(AUTUMN, WINTER),
                    Formality.BUSINESS, ItemStatus.CLEAN),
            item("red-dress", ItemType.DRESS, Colour.RED, Pattern.PLAIN, Fabric.SILK, Set.of(SUMMER),
                    Formality.FORMAL, ItemStatus.CLEAN),
            item("black-heels", ItemType.SHOES, Colour.BLACK, Pattern.PLAIN, Fabric.LEATHER,
                    Set.of(SPRING, SUMMER, AUTUMN), Formality.FORMAL, ItemStatus.CLEAN),
            item("beige-jumper", ItemType.TOP, Colour.BEIGE, Pattern.PLAIN, Fabric.KNIT, Set.of(AUTUMN, WINTER),
                    Formality.CASUAL, ItemStatus.IN_WASH),
            item("green-skirt", ItemType.BOTTOM, Colour.GREEN, Pattern.FLORAL, Fabric.LINEN, Set.of(SUMMER),
                    Formality.SMART_CASUAL, ItemStatus.ON_TRIP));

    @TestConfiguration
    static class TwelveItems {
        @Bean
        @Primary
        ItemCatalog twelveItemsCatalog() {
            return new InMemoryItemCatalog(ITEMS);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    // --- answers -----------------------------------------------------------------------------------------------

    @Test
    void plainSuggestionsAreTheDomainsOwnAndTheBusinessOutfitComesFirst() throws Exception {
        JsonNode body = ok("/outfits/suggestions");
        same(body, domain(request(10, null, null, null)));
        assertFalse(body.get("suggestions").isEmpty(), body.toString());
        assertEquals(Set.of("white-shirt", "navy-trousers", "black-loafers", "dotted-scarf"),
                ids(body.get("suggestions").get(0)), body.toString());
        assertEquals(5, body.get("suggestions").get(0).get("score").asInt(), body.toString());
        for (JsonNode s : body.get("suggestions")) {
            for (JsonNode i : s.get("items")) {
                assertEquals("CLEAN", i.get("status").asString(), "only clean items take part: " + s);
            }
        }
    }

    @Test
    void theLimitCutsTheAnswer() throws Exception {
        JsonNode body = ok("/outfits/suggestions?limit=1");
        same(body, domain(request(1, null, null, null)));
        assertEquals(1, body.get("suggestions").size(), body.toString());
    }

    @Test
    void anOccasionFiltersTheOutfits() throws Exception {
        JsonNode body = ok("/outfits/suggestions?occasion=WEEKEND");
        same(body, domain(request(10, Occasion.WEEKEND, null, null)));
        assertFalse(body.get("suggestions").isEmpty(), body.toString());
        for (JsonNode s : body.get("suggestions")) {
            for (JsonNode i : s.get("items")) {
                assertEquals("CASUAL", i.get("formality").asString(), "only casual items fit here: " + s);
            }
        }
    }

    @Test
    void weatherFiltersTheOutfits() throws Exception {
        JsonNode body = ok("/outfits/suggestions?celsius=-5&snow=true&rain=false");
        same(body, domain(request(10, null, new Weather(-5, false, true), null)));

        JsonNode warm = ok("/outfits/suggestions?celsius=24&occasion=OFFICE&limit=3");
        same(warm, domain(request(3, Occasion.OFFICE, new Weather(24, false, false), null)));
    }

    @Test
    void outfitsAroundATopAllContainIt() throws Exception {
        JsonNode body = ok("/items/striped-tee/outfits");
        same(body, domain(request(10, null, null, new ItemId("striped-tee"))));
        assertFalse(body.get("suggestions").isEmpty(), body.toString());
        for (JsonNode s : body.get("suggestions")) {
            assertTrue(ids(s).contains("striped-tee"), "every suggestion has the item: " + s);
        }

        JsonNode withParams = ok("/items/white-shirt/outfits?limit=2&occasion=OFFICE&celsius=15&rain=true");
        same(withParams, domain(request(2, Occasion.OFFICE, new Weather(15, true, false), new ItemId("white-shirt"))));
    }

    // --- errors ------------------------------------------------------------------------------------------------

    @Test
    void anItemInTheWashIs409() throws Exception {
        JsonNode error = error("/items/beige-jumper/outfits", 409);
        assertEquals("ITEM_NOT_CLEAN", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains("beige-jumper"), error.toString());
        assertEquals("ITEM_NOT_CLEAN", error("/items/green-skirt/outfits?occasion=WEEKEND", 409).get("code").asString());
    }

    @Test
    void anUnknownIdIs404() throws Exception {
        JsonNode error = error("/items/no-such-item/outfits", 404);
        assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
    }

    static Stream<String> badQueries() {
        return Stream.of("limit=0", "limit=21", "limit=-1", "limit=many", "limit=1.5",
                "occasion=PARTY", "occasion=office",
                "celsius=warm", "celsius=2.5", "celsius=61", "celsius=-61",
                "rain=true", "snow=true", "rain=false", "rain=true&snow=true",
                "celsius=5&rain=maybe", "celsius=5&snow=yes-please");
    }

    @ParameterizedTest
    @MethodSource("badQueries")
    void eachBadParameterIs400OnBothEndpoints(String query) throws Exception {
        for (String path : List.of("/outfits/suggestions", "/items/white-shirt/outfits")) {
            JsonNode error = error(path + "?" + query, 400);
            assertEquals("BAD_REQUEST", error.get("code").asString(), path + "?" + query + ": " + error);
        }
    }

    @Test
    void aBlankIdIs400() throws Exception {
        JsonNode error = error("/items/%20/outfits", 400);
        assertEquals("BAD_REQUEST", error.get("code").asString(), error.toString());
    }

    // --- the contract knows every domain code ------------------------------------------------------------------

    @Test
    void everyDomainCodeIsInTheContract() {
        List<String> checks = new ArrayList<>(List.of("PREFILTER", "OCCASION", "REPEAT", "PAIRS"));
        for (WholeVerdict.Check c : WholeVerdict.Check.values()) {
            checks.add(c.name());
        }
        for (WeatherVerdict.Check c : WeatherVerdict.Check.values()) {
            checks.add(c.name());
        }
        List<String> codes = new ArrayList<>(List.of("NOT_CLEAN", "WRONG_FORMALITY", "NO_OUTFIT"));
        for (WholeVerdict.Code c : WholeVerdict.Code.values()) {
            codes.add(c.name());
        }
        for (OccasionVerdict.Code c : OccasionVerdict.Code.values()) {
            codes.add(c.name());
        }
        for (WeatherVerdict.Code c : WeatherVerdict.Code.values()) {
            codes.add(c.name());
        }
        for (RepeatVerdict.Code c : RepeatVerdict.Code.values()) {
            codes.add(c.name());
        }
        for (String check : checks) {
            valid(CHECK_LINE, checkLine(new CheckLine(check, true, "COMPLETE", List.of(new ItemId("a")), "Fine.")));
            valid(REJECTION, "{\"check\":\"%s\",\"code\":\"COMPLETE\",\"count\":1}".formatted(check));
        }
        for (String code : codes) {
            valid(CHECK_LINE, checkLine(new CheckLine("COMPLETE", false, code, List.of(), "Not fine.")));
            valid(REJECTION, "{\"check\":\"COMPLETE\",\"code\":\"%s\",\"count\":2}".formatted(code));
        }
        for (RankCriterion criterion : RankCriterion.values()) {
            for (boolean earned : List.of(true, false)) {
                ScoreLine line = new ScoreLine(criterion, earned, earned ? criterion.points() : 0, "Because.");
                valid(SCORE_LINE, json.writeValueAsString(java.util.Map.of("criterion", line.criterion().name(),
                        "earned", line.earned(), "points", line.points(), "reason", line.reason())));
            }
        }
        // And the schemas still refuse what is not a code.
        assertFalse(CHECK_LINE.validate(checkLine(new CheckLine("COMPLETE", true, "MAYBE", List.of(), "?")),
                InputFormat.JSON).isEmpty());
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static SuggestRequest request(int limit, Occasion occasion, Weather weather, ItemId anchor) {
        return new SuggestRequest(limit, Optional.ofNullable(anchor), Optional.ofNullable(occasion),
                Optional.ofNullable(weather), Optional.empty());
    }

    static SuggestResult domain(SuggestRequest request) {
        return Suggest.standard().suggest(ITEMS, request);
    }

    String checkLine(CheckLine l) {
        return json.writeValueAsString(java.util.Map.of("check", l.check(), "goes", l.goes(), "code", l.code(),
                "items", l.items().stream().map(ItemId::value).toList(), "reason", l.reason()));
    }

    /** The body says exactly what the domain said, in its order. */
    static void same(JsonNode body, SuggestResult expected) {
        String ctx = body.toString();
        assertEquals(expected.candidatesTried(), body.get("candidatesTried").asInt(), ctx);
        assertEquals(expected.missing().stream().map(ItemType::name).toList(), strings(body.get("missing")), ctx);
        assertEquals(expected.rejections().size(), body.get("rejections").size(), ctx);
        for (int i = 0; i < expected.rejections().size(); i++) {
            Rejection r = expected.rejections().get(i);
            JsonNode node = body.get("rejections").get(i);
            assertEquals(r.check(), node.get("check").asString(), ctx);
            assertEquals(r.code(), node.get("code").asString(), ctx);
            assertEquals(r.count(), node.get("count").asInt(), ctx);
        }
        assertEquals(expected.suggestions().size(), body.get("suggestions").size(), ctx);
        for (int i = 0; i < expected.suggestions().size(); i++) {
            Suggestion s = expected.suggestions().get(i);
            JsonNode node = body.get("suggestions").get(i);
            assertEquals(s.outfit().items().stream().map(item -> item.id().value()).toList(),
                    strings(node.get("items"), "id"), ctx);
            assertEquals(s.score(), node.get("score").asInt(), ctx);
            assertEquals(s.scoreLines().size(), node.get("scoreLines").size(), ctx);
            for (int k = 0; k < s.scoreLines().size(); k++) {
                ScoreLine l = s.scoreLines().get(k);
                JsonNode line = node.get("scoreLines").get(k);
                assertEquals(l.criterion().name(), line.get("criterion").asString(), ctx);
                assertEquals(l.earned(), line.get("earned").asBoolean(), ctx);
                assertEquals(l.points(), line.get("points").asInt(), ctx);
                assertEquals(l.reason(), line.get("reason").asString(), ctx);
            }
            assertEquals(s.checks().size(), node.get("checks").size(), ctx);
            for (int k = 0; k < s.checks().size(); k++) {
                CheckLine l = s.checks().get(k);
                JsonNode line = node.get("checks").get(k);
                assertEquals(l.check(), line.get("check").asString(), ctx);
                assertEquals(l.goes(), line.get("goes").asBoolean(), ctx);
                assertEquals(l.code(), line.get("code").asString(), ctx);
                assertEquals(l.items().stream().map(ItemId::value).toList(), strings(line.get("items")), ctx);
                assertEquals(l.reason(), line.get("reason").asString(), ctx);
            }
            List<WhyLine> why = Explain.outfit(s.outfit());
            assertEquals(why.size(), node.get("why").size(), ctx);
            for (int k = 0; k < why.size(); k++) {
                WhyLine l = why.get(k);
                JsonNode line = node.get("why").get(k);
                assertEquals(l.rule().name(), line.get("rule").asString(), ctx);
                assertEquals(l.goes(), line.get("goes").asBoolean(), ctx);
                assertEquals(l.code().name(), line.get("code").asString(), ctx);
                assertEquals(l.reason(), line.get("reason").asString(), ctx);
            }
        }
    }

    static List<String> strings(JsonNode array) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.asString()));
        return out;
    }

    static List<String> strings(JsonNode array, String field) {
        List<String> out = new ArrayList<>();
        array.forEach(n -> out.add(n.get(field).asString()));
        return out;
    }

    static Set<String> ids(JsonNode suggestion) {
        return new HashSet<>(strings(suggestion.get("items"), "id"));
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
