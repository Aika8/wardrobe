package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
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
import wardrobe.domain.outfit.Explain;
import wardrobe.domain.outfit.Outfit;
import wardrobe.domain.outfit.WhyLine;
import wardrobe.domain.suggest.CheckLine;
import wardrobe.domain.suggest.Suggest;
import wardrobe.domain.weather.Weather;

/**
 * {@code POST /outfits/fit} over real HTTP against a catalogue of invented items: the check lines are the domain's
 * {@link Suggest#checks} (no repeat), the why lines {@link Explain#outfit}, and {@code ok} is true only when every one
 * of them says yes. Every request and answer is checked against the contract ({@code api/openapi.yaml}). Errors:
 * unknown id 404; empty list, unreadable body, bad occasion or weather 400. Read-only.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FitApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema REQUEST =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/FitRequest"));
    static final Schema ANSWER =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/FitAnswer"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final Set<Season> ALL = Set.of(Season.values());

    /** A complete outfit (top, bottom, shoes, coat) of invented, plain, neutral, office-like items, and one in the wash. */
    static final List<Item> ITEMS = List.of(
            item("fit-shirt", "Grey shirt", ItemType.TOP, Colour.GREY, Fabric.COTTON, ItemStatus.CLEAN),
            item("fit-trousers", "Black trousers", ItemType.BOTTOM, Colour.BLACK, Fabric.WOOL, ItemStatus.CLEAN),
            item("fit-boots", "Brown boots", ItemType.SHOES, Colour.BROWN, Fabric.LEATHER, ItemStatus.CLEAN),
            item("fit-coat", "Navy coat", ItemType.OUTERWEAR, Colour.NAVY, Fabric.WOOL, ItemStatus.CLEAN),
            item("fit-washed-shirt", "White shirt", ItemType.TOP, Colour.WHITE, Fabric.COTTON, ItemStatus.IN_WASH));

    static Item item(String id, String name, ItemType type, Colour colour, Fabric fabric, ItemStatus status) {
        return new Item(new ItemId(id), name, type, colour, Pattern.PLAIN, fabric, ALL, Formality.SMART_CASUAL, status);
    }

    @TestConfiguration
    static class InventedItems {
        @Bean
        @Primary
        ItemCatalog inventedCatalog() {
            return new InMemoryItemCatalog(ITEMS);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    static final List<String> COMPLETE = List.of("fit-shirt", "fit-trousers", "fit-boots", "fit-coat");
    static final List<String> NO_COAT = List.of("fit-shirt", "fit-trousers", "fit-boots");

    @Test
    void aCompleteOutfitWithoutOccasionOrWeatherIsOk() throws Exception {
        JsonNode body = fit(COMPLETE, null, null);

        assertTrue(body.get("ok").asBoolean(), body.toString());
        assertEquals(List.of("ACCENTS", "COMPLETE", "ACCESSORIES"), checkNames(body), body.toString());
        assertEquals(List.of("FORMALITY", "COLOUR", "PATTERN", "SEASON", "CLEAN"), whyRules(body), body.toString());
        assertAllGo(body);
        assertTheDomainsOwn(body, COMPLETE, Optional.empty(), Optional.empty());
    }

    @Test
    void theSameOutfitForTheOfficeOnAMildDryDayIsOkWithEveryCheck() throws Exception {
        JsonNode body = fit(COMPLETE, "OFFICE", new Weather(5, false, false));

        assertTheDomainsOwn(body, COMPLETE, Optional.of(Occasion.OFFICE), Optional.of(new Weather(5, false, false)));
        assertEquals(List.of("ACCENTS", "COMPLETE", "ACCESSORIES", "OCCASION", "SEASON", "OUTERWEAR", "FABRIC",
                "SHOES"), checkNames(body), body.toString());
        boolean all = allGo(body.get("checks")) && allGo(body.get("why"));
        assertEquals(all, body.get("ok").asBoolean(), body.toString());
    }

    @Test
    void withoutACoatAtMinusFiveForTheOfficeTheOuterwearLineFails() throws Exception {
        Weather cold = new Weather(-5, false, false);
        JsonNode body = fit(NO_COAT, "OFFICE", cold);

        assertFalse(body.get("ok").asBoolean(), body.toString());
        JsonNode outerwear = line(body, "OUTERWEAR");
        assertFalse(outerwear.get("goes").asBoolean(), outerwear.toString());
        assertEquals("OUTERWEAR_MISSING", outerwear.get("code").asString(), outerwear.toString());
        JsonNode occasion = line(body, "OCCASION");
        assertTrue(occasion.get("goes").asBoolean(), occasion.toString());
        assertTheDomainsOwn(body, NO_COAT, Optional.of(Occasion.OFFICE), Optional.of(cold));
    }

    @Test
    void anItemInTheWashMakesItNotOk() throws Exception {
        List<String> ids = List.of("fit-washed-shirt", "fit-trousers", "fit-boots", "fit-coat");
        JsonNode body = fit(ids, null, null);

        assertFalse(body.get("ok").asBoolean(), body.toString());
        JsonNode clean = body.get("why").get(4);
        assertEquals("CLEAN", clean.get("rule").asString());
        assertFalse(clean.get("goes").asBoolean(), clean.toString());
        assertEquals("NOT_CLEAN", clean.get("code").asString());
        assertTheDomainsOwn(body, ids, Optional.empty(), Optional.empty());
    }

    @Test
    void aPairAloneIsNotComplete() throws Exception {
        JsonNode body = fit(List.of("fit-shirt", "fit-trousers"), null, null);

        assertFalse(body.get("ok").asBoolean(), body.toString());
        JsonNode complete = line(body, "COMPLETE");
        assertEquals("MISSING_SHOES", complete.get("code").asString(), complete.toString());
    }

    @Test
    void unknownIdIs404() throws Exception {
        HttpResponse<String> res = post("{\"items\": [\"fit-shirt\", \"no-such-item\"]}");

        assertEquals(404, res.statusCode(), res.body());
        assertError(res, "UNKNOWN_ITEM");
        assertTrue(res.body().contains("no-such-item"), res.body());
    }

    @Test
    void badBodiesAre400() throws Exception {
        for (String body : List.of("{\"items\": []}", "{}", "{\"items\": null}", "{\"items\": [\"\"]}",
                "{\"items\": [null]}", "not json", "", "{\"items\": \"fit-shirt\"}",
                "{\"items\": [\"fit-shirt\"], \"occasion\": \"PARTY\"}",
                "{\"items\": [\"fit-shirt\"], \"occasion\": 3}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 99, \"rain\": false, \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": \"cold\", \"rain\": false, \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 5}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 5, \"rain\": \"maybe\", \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": \"cold\"}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": -0.9, \"rain\": false, \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 1.7, \"rain\": false, \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": \"5\", \"rain\": false, \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 5, \"rain\": \"true\", \"snow\": false}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 5, \"rain\": false, \"snow\": 0}}",
                "{\"items\": [\"fit-shirt\"], \"weather\": {\"celsius\": 99999999999, \"rain\": false,"
                        + " \"snow\": false}}")) {
            HttpResponse<String> res = post(body);
            assertEquals(400, res.statusCode(), body + " → " + res.body());
            assertError(res, "BAD_REQUEST");
        }
    }

    @Test
    void anUnknownIdWithABadOccasionIsStillABadRequest() throws Exception {
        HttpResponse<String> res = post("{\"items\": [\"no-such-item\"], \"occasion\": \"PARTY\"}");

        assertEquals(400, res.statusCode(), res.body());
        assertTrue(res.body().contains("occasion"), res.body());
    }

    @Test
    void badOccasionAndWeatherAreAgainstTheContractToo() {
        assertFalse(REQUEST.validate("{\"items\": [\"a\"], \"occasion\": \"PARTY\"}", InputFormat.JSON).isEmpty());
        assertFalse(REQUEST.validate("{\"items\": [\"a\"], \"weather\": {\"celsius\": 99, \"rain\": false,"
                + " \"snow\": false}}", InputFormat.JSON).isEmpty());
        assertFalse(REQUEST.validate("{\"items\": []}", InputFormat.JSON).isEmpty());
    }

    void assertTheDomainsOwn(JsonNode body, List<String> ids, Optional<Occasion> occasion, Optional<Weather> weather) {
        Outfit outfit = new Outfit(ids.stream().map(id -> ITEMS.stream()
                .filter(i -> i.id().value().equals(id)).findFirst().orElseThrow()).toList());
        List<CheckLine> checks = Suggest.checks(outfit, occasion, weather, Optional.empty());
        assertEquals(checks.size(), body.get("checks").size(), body.toString());
        for (int i = 0; i < checks.size(); i++) {
            CheckLine expected = checks.get(i);
            JsonNode line = body.get("checks").get(i);
            assertEquals(expected.check(), line.get("check").asString(), line.toString());
            assertEquals(expected.goes(), line.get("goes").asBoolean(), line.toString());
            assertEquals(expected.code(), line.get("code").asString(), line.toString());
            assertEquals(expected.items().stream().map(ItemId::value).toList(), strings(line.get("items")));
            assertEquals(expected.reason(), line.get("reason").asString());
        }
        List<WhyLine> why = Explain.outfit(outfit);
        assertEquals(why.size(), body.get("why").size(), body.toString());
        for (int i = 0; i < why.size(); i++) {
            WhyLine expected = why.get(i);
            JsonNode line = body.get("why").get(i);
            assertEquals(expected.rule().name(), line.get("rule").asString(), line.toString());
            assertEquals(expected.goes(), line.get("goes").asBoolean(), line.toString());
            assertEquals(expected.code().name(), line.get("code").asString(), line.toString());
            assertEquals(expected.reason(), line.get("reason").asString());
        }
        if (body.get("ok").asBoolean()) {
            assertTrue(allGo(body.get("checks")) && allGo(body.get("why")), "ok with a ✗ line: " + body);
        }
    }

    void assertAllGo(JsonNode body) {
        assertTrue(allGo(body.get("checks")), body.toString());
        assertTrue(allGo(body.get("why")), body.toString());
    }

    static boolean allGo(JsonNode lines) {
        for (JsonNode line : lines) {
            if (!line.get("goes").asBoolean()) {
                return false;
            }
        }
        return true;
    }

    static JsonNode line(JsonNode body, String check) {
        for (JsonNode line : body.get("checks")) {
            if (line.get("check").asString().equals(check)) {
                return line;
            }
        }
        throw new AssertionError("no " + check + " line in " + body);
    }

    static List<String> checkNames(JsonNode body) {
        List<String> names = new ArrayList<>();
        body.get("checks").forEach(l -> names.add(l.get("check").asString()));
        return names;
    }

    static List<String> whyRules(JsonNode body) {
        List<String> names = new ArrayList<>();
        body.get("why").forEach(l -> names.add(l.get("rule").asString()));
        return names;
    }

    void assertError(HttpResponse<String> res, String code) throws Exception {
        List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + res.body());
        assertEquals(code, json.readTree(res.body()).get("code").asString());
    }

    JsonNode fit(List<String> ids, String occasion, Weather weather) throws Exception {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("items", ids);
        if (occasion != null) {
            request.put("occasion", occasion);
        }
        if (weather != null) {
            request.put("weather", Map.of("celsius", weather.celsius(), "rain", weather.rain(), "snow", weather.snow()));
        }
        String text = json.writeValueAsString(request);
        List<Error> requestErrors = REQUEST.validate(text, InputFormat.JSON);
        assertTrue(requestErrors.isEmpty(), "FitRequest violated: " + requestErrors + " in " + text);
        HttpResponse<String> res = post(text);
        assertEquals(200, res.statusCode(), text + " → " + res.body());
        List<Error> errors = ANSWER.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "FitAnswer violated: " + errors + " in " + res.body());
        return json.readTree(res.body());
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/outfits/fit"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(v -> values.add(v.asString()));
        return values;
    }
}
