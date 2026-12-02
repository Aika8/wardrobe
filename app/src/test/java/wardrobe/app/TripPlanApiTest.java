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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.Item;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemType;
import wardrobe.domain.Season;
import wardrobe.domain.match.Combination;
import wardrobe.domain.trip.PackTrip;
import wardrobe.domain.trip.PackingList;
import wardrobe.domain.trip.Trip;

/**
 * {@code POST /trips/plan} over real HTTP against the seed catalogue: the answer is the domain's {@link PackTrip#pack}
 * with the standard rule, only CLEAN items are packed, shortages are listed, nothing changes status, and a bad field is
 * a 400 {@code Error} naming it. Every request and answer is checked against the contract ({@code api/openapi.yaml}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TripPlanApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema REQUEST =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/TripRequest"));
    static final Schema PLAN =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/TripPlan"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    /** Seed items that are not clean (in the wash, in repair, on a trip). */
    static final List<String> NOT_CLEAN = List.of("blue-jeans", "beige-coat", "green-dress");

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    ItemCatalog catalog;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aShortSummerTripPacksOnlyCleanItems() throws Exception {
        Trip trip = new Trip(3, 20, 28, false);
        JsonNode body = plan(trip);

        assertEquals("[\"SUMMER\"]", body.get("seasons").toString());
        List<String> ids = packedIds(body);
        assertFalse(ids.isEmpty(), body.toString());
        for (JsonNode slot : body.get("slots")) {
            for (JsonNode item : slot.get("items")) {
                assertEquals("CLEAN", item.get("status").asString(), item.toString());
            }
        }
        for (String notClean : NOT_CLEAN) {
            assertFalse(ids.contains(notClean), notClean + " packed: " + body);
        }
        assertTheDomainsOwn(trip, body);
    }

    @Test
    void aLongWinterTripReportsShortages() throws Exception {
        Trip trip = new Trip(14, -20, -5, false);
        JsonNode body = plan(trip);

        assertEquals("[\"WINTER\"]", body.get("seasons").toString());
        assertFalse(body.get("shortages").isEmpty(), body.toString());
        for (JsonNode shortage : body.get("shortages")) {
            assertTrue(shortage.get("found").asInt() < shortage.get("needed").asInt(), shortage.toString());
            assertTrue(shortage.get("message").asString().contains(shortage.get("type").asString()),
                    shortage.toString());
        }
        assertTheDomainsOwn(trip, body);
    }

    @Test
    void slotsComeInItemTypeOrderWithOuterwearOnlyWhenCold() throws Exception {
        JsonNode cold = plan(new Trip(4, -5, 8, true));
        assertEquals(List.of("TOP", "BOTTOM", "OUTERWEAR", "SHOES"), slotTypes(cold), cold.toString());
        assertEquals(List.of("WINTER", "SPRING", "AUTUMN"), strings(cold.get("seasons")), cold.toString());

        JsonNode warm = plan(new Trip(4, 18, 25, true));
        assertEquals(List.of("TOP", "BOTTOM", "SHOES"), slotTypes(warm), warm.toString());
    }

    @Test
    void aPlanChangesNoStatus() throws Exception {
        Map<String, String> before = statuses();
        plan(new Trip(10, -10, 25, false));
        assertEquals(before, statuses());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"days\": 0, \"minTemp\": 20, \"maxTemp\": 28, \"laundry\": false}      | days",
            "{\"days\": 61, \"minTemp\": 20, \"maxTemp\": 28, \"laundry\": false}     | days",
            "{\"days\": 2.5, \"minTemp\": 20, \"maxTemp\": 28, \"laundry\": false}    | days",
            "{\"days\": \"4\", \"minTemp\": 20, \"maxTemp\": 28, \"laundry\": false}  | days",
            "{\"minTemp\": 20, \"maxTemp\": 28, \"laundry\": false}                   | days",
            "{\"days\": 3, \"minTemp\": -51, \"maxTemp\": 28, \"laundry\": false}     | minTemp",
            "{\"days\": 3, \"maxTemp\": 28, \"laundry\": false}                       | minTemp",
            "{\"days\": 3, \"minTemp\": 20, \"maxTemp\": 51, \"laundry\": false}      | maxTemp",
            "{\"days\": 3, \"minTemp\": 20, \"maxTemp\": 10, \"laundry\": false}      | minTemp",
            "{\"days\": 3, \"minTemp\": 20, \"maxTemp\": 28, \"laundry\": \"no\"}     | laundry",
            "{\"days\": 3, \"minTemp\": 20, \"maxTemp\": 28}                          | laundry",
            "not json                                                                | days"})
    void aBadFieldIsA400NamingIt(String requestBody, String field) throws Exception {
        HttpResponse<String> response = post(requestBody);

        assertEquals(400, response.statusCode(), requestBody + " → " + response.body());
        assertValid(ERROR, response.body());
        JsonNode body = json.readTree(response.body());
        assertEquals("BAD_REQUEST", body.get("code").asString());
        assertTrue(body.get("message").asString().contains(field), body.toString());
    }

    @Test
    void theRangeEndsAreAccepted() throws Exception {
        assertEquals(200, post("{\"days\": 1, \"minTemp\": -50, \"maxTemp\": -50, \"laundry\": true}").statusCode());
        assertEquals(200, post("{\"days\": 60, \"minTemp\": 50, \"maxTemp\": 50, \"laundry\": false}").statusCode());
    }

    /** The answer is exactly the domain's packing list over the catalogue as it is now. */
    private void assertTheDomainsOwn(Trip trip, JsonNode body) {
        PackingList expected = PackTrip.pack(trip, catalog.all(), Combination.standard());
        assertEquals(expected.needs().seasons().stream().map(Season::name).toList(), strings(body.get("seasons")));
        List<String> slots = new ArrayList<>();
        List<String> expectedSlots = new ArrayList<>();
        expected.chosen().forEach((type, items) -> expectedSlots.add(type + " " + expected.needs().counts().get(type)
                + " " + items.stream().map(i -> i.id().value()).toList()));
        for (JsonNode slot : body.get("slots")) {
            List<String> ids = new ArrayList<>();
            slot.get("items").forEach(i -> ids.add(i.get("id").asString()));
            slots.add(slot.get("type").asString() + " " + slot.get("needed").asInt() + " " + ids);
        }
        assertEquals(expectedSlots, slots, body.toString());
        List<String> shortages = new ArrayList<>();
        body.get("shortages").forEach(s -> shortages.add(s.get("type").asString() + " " + s.get("needed").asInt()
                + " " + s.get("found").asInt() + " " + s.get("message").asString()));
        assertEquals(expected.shortages().stream()
                .map(s -> s.slot() + " " + s.needed() + " " + s.found() + " " + s.message()).toList(), shortages);
    }

    private JsonNode plan(Trip trip) throws Exception {
        String request = "{\"days\": " + trip.days() + ", \"minTemp\": " + trip.minTemp() + ", \"maxTemp\": "
                + trip.maxTemp() + ", \"laundry\": " + trip.laundry() + "}";
        assertValid(REQUEST, request);
        HttpResponse<String> response = post(request);
        assertEquals(200, response.statusCode(), response.body());
        assertValid(PLAN, response.body());
        return json.readTree(response.body());
    }

    private HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/trips/plan"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private Map<String, String> statuses() {
        Map<String, String> statuses = new LinkedHashMap<>();
        for (Item item : catalog.all()) {
            statuses.put(item.id().value(), item.status().name());
        }
        return statuses;
    }

    private static List<String> packedIds(JsonNode body) {
        List<String> ids = new ArrayList<>();
        body.get("slots").forEach(slot -> slot.get("items").forEach(i -> ids.add(i.get("id").asString())));
        return ids;
    }

    private static List<String> slotTypes(JsonNode body) {
        List<String> types = new ArrayList<>();
        body.get("slots").forEach(slot -> types.add(ItemType.valueOf(slot.get("type").asString()).name()));
        return types;
    }

    private static List<String> strings(JsonNode array) {
        List<String> values = new ArrayList<>();
        array.forEach(v -> values.add(v.asString()));
        return values;
    }

    private static void assertValid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), errors + " in " + body);
    }
}
