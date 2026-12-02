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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code POST /trips/departures} and {@code POST /trips/returns} over real HTTP against the seed catalogue: two clean
 * items depart and show ON_TRIP in {@code GET /items} (and in their history, so the app's one {@code ChangeStatus} is
 * used); a departure with an item in the wash is 409 and moves nothing; a return brings one item back clean and one to
 * the wash; a return of an item not on a trip is 409 and moves nothing; an unknown id is 404; malformed bodies are 400.
 * Every body is checked against the contract ({@code api/openapi.yaml}). A fresh context per test, so the seed
 * statuses start the same each time.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TripMovesApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ITEMS = schema("TripItems");
    static final Schema ERROR = schema("Error");
    static final Schema DEPARTURE = schema("TripDeparture");
    static final Schema RETURN = schema("TripReturn");

    static Schema schema(String name) {
        return SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + name));
    }

    static final String DEPARTURES = "/trips/departures";
    static final String RETURNS = "/trips/returns";

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void twoCleanItemsDepartAndAreOnTheTrip() throws Exception {
        JsonNode moved = ok(DEPARTURES, "{\"items\": [\"white-shirt\", \"striped-tee\"]}");

        assertEquals(List.of("white-shirt", "striped-tee"), ids(moved));
        moved.get("items").forEach(item -> assertEquals("ON_TRIP", item.get("status").asString(), item.toString()));
        Map<String, String> statuses = statuses();
        assertEquals("ON_TRIP", statuses.get("white-shirt"));
        assertEquals("ON_TRIP", statuses.get("striped-tee"));
        assertEquals("CLEAN", statuses.get("navy-trousers"));

        JsonNode history = json.readTree(get("/items/white-shirt/history").body());
        JsonNode changes = history.get("changes");
        assertEquals(1, changes.size(), history.toString());
        assertEquals("CLEAN", changes.get(0).get("from").asString(), history.toString());
        assertEquals("ON_TRIP", changes.get(0).get("to").asString(), history.toString());
    }

    @Test
    void aDepartureWithAnItemInTheWashIs409AndMovesNothing() throws Exception {
        Map<String, String> before = statuses();

        JsonNode error = refused(DEPARTURES, "{\"items\": [\"white-shirt\", \"blue-jeans\", \"beige-coat\"]}", 409);

        assertEquals("ILLEGAL_STATUS_CHANGE", error.get("code").asString(), error.toString());
        String message = error.get("message").asString();
        assertTrue(message.contains("Blue jeans") && message.contains("Beige coat"), error.toString());
        assertEquals(before, statuses());
    }

    @Test
    void itemsComeBackOneCleanAndOneToTheWash() throws Exception {
        ok(DEPARTURES, "{\"items\": [\"white-shirt\", \"striped-tee\"]}");

        JsonNode back = ok(RETURNS, "{\"items\": [{\"id\": \"striped-tee\", \"status\": \"IN_WASH\"},"
                + " {\"id\": \"white-shirt\", \"status\": \"CLEAN\"}]}");

        assertEquals(List.of("striped-tee", "white-shirt"), ids(back));
        assertEquals("IN_WASH", back.get("items").get(0).get("status").asString(), back.toString());
        assertEquals("CLEAN", back.get("items").get(1).get("status").asString(), back.toString());
        Map<String, String> statuses = statuses();
        assertEquals("IN_WASH", statuses.get("striped-tee"));
        assertEquals("CLEAN", statuses.get("white-shirt"));
    }

    @Test
    void aReturnOfAnItemNotOnATripIs409AndMovesNothing() throws Exception {
        Map<String, String> before = statuses();

        JsonNode error = refused(RETURNS, "{\"items\": [{\"id\": \"green-dress\", \"status\": \"CLEAN\"},"
                + " {\"id\": \"white-shirt\", \"status\": \"CLEAN\"}]}", 409);

        assertEquals("ILLEGAL_STATUS_CHANGE", error.get("code").asString(), error.toString());
        assertTrue(error.get("message").asString().contains("White shirt"), error.toString());
        assertEquals(before, statuses());
    }

    @Test
    void anUnknownItemIs404AndMovesNothing() throws Exception {
        Map<String, String> before = statuses();

        JsonNode departure = refused(DEPARTURES, "{\"items\": [\"white-shirt\", \"no-such-item\"]}", 404);
        JsonNode comeBack = refused(RETURNS, "{\"items\": [{\"id\": \"green-dress\", \"status\": \"CLEAN\"},"
                + " {\"id\": \"no-such-item\", \"status\": \"CLEAN\"}]}", 404);

        for (JsonNode error : List.of(departure, comeBack)) {
            assertEquals("UNKNOWN_ITEM", error.get("code").asString(), error.toString());
            assertTrue(error.get("message").asString().contains("no-such-item"), error.toString());
        }
        assertEquals(before, statuses());
    }

    @Test
    void malformedRequestsAre400AndMoveNothing() throws Exception {
        Map<String, String> before = statuses();
        List<List<String>> cases = List.of(
                List.of(DEPARTURES, "{\"items\": []}"),
                List.of(DEPARTURES, "{}"),
                List.of(DEPARTURES, "{\"items\": [\"white-shirt\", \"white-shirt\"]}"),
                List.of(DEPARTURES, "{\"items\": [\"white-shirt\", \" \"]}"),
                List.of(DEPARTURES, "not json"),
                List.of(RETURNS, "{\"items\": []}"),
                List.of(RETURNS, "{}"),
                List.of(RETURNS, "{\"items\": [{\"id\": \"green-dress\", \"status\": \"CLEAN\"},"
                        + " {\"id\": \"green-dress\", \"status\": \"IN_WASH\"}]}"),
                List.of(RETURNS, "{\"items\": [{\"id\": \"green-dress\", \"status\": \"IN_REPAIR\"}]}"),
                List.of(RETURNS, "{\"items\": [{\"id\": \"green-dress\", \"status\": \"ON_TRIP\"}]}"),
                List.of(RETURNS, "{\"items\": [{\"id\": \"green-dress\"}]}"),
                List.of(RETURNS, "{\"items\": [{\"id\": \"\", \"status\": \"CLEAN\"}]}"),
                List.of(RETURNS, "{\"items\": [{\"id\": \"green-dress\", \"status\": \"DIRTY\"}]}"),
                List.of(RETURNS, "{\"items\": [\"green-dress\"]}"),
                List.of(RETURNS, "not json"));
        for (List<String> c : cases) {
            JsonNode error = refused(c.get(0), c.get(1), 400);
            assertEquals("BAD_REQUEST", error.get("code").asString(), c + " → " + error);
        }
        assertEquals(before, statuses());
    }

    @Test
    void theRequestsInThisTestMatchTheContract() {
        valid(DEPARTURE, "{\"items\": [\"white-shirt\", \"striped-tee\"]}");
        valid(RETURN, "{\"items\": [{\"id\": \"striped-tee\", \"status\": \"IN_WASH\"},"
                + " {\"id\": \"white-shirt\", \"status\": \"CLEAN\"}]}");
        List<Error> errors = RETURN.validate("{\"items\": [{\"id\": \"green-dress\", \"status\": \"IN_REPAIR\"}]}",
                InputFormat.JSON);
        assertTrue(!errors.isEmpty(), "the contract lets a trip return go to IN_REPAIR");
    }

    // --- helpers -----------------------------------------------------------------------------------------------

    static List<String> ids(JsonNode moved) {
        List<String> out = new ArrayList<>();
        moved.get("items").forEach(n -> out.add(n.get("id").asString()));
        return out;
    }

    static void valid(Schema schema, String body) {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "violated: " + errors + " in " + body);
    }

    /** Every item's status by id, as {@code GET /items} shows them. */
    Map<String, String> statuses() throws Exception {
        HttpResponse<String> res = get("/items");
        assertEquals(200, res.statusCode(), res.body());
        Map<String, String> out = new LinkedHashMap<>();
        json.readTree(res.body()).forEach(item -> out.put(item.get("id").asString(), item.get("status").asString()));
        return out;
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> post(String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    JsonNode ok(String path, String body) throws Exception {
        HttpResponse<String> res = post(path, body);
        assertEquals(200, res.statusCode(), body + ": " + res.body());
        valid(ITEMS, res.body());
        return json.readTree(res.body());
    }

    JsonNode refused(String path, String body, int status) throws Exception {
        HttpResponse<String> res = post(path, body);
        assertEquals(status, res.statusCode(), path + " " + body + ": " + res.body());
        valid(ERROR, res.body());
        return json.readTree(res.body());
    }
}
