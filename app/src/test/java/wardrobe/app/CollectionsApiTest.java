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
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.annotation.DirtiesContext;
import wardrobe.domain.ItemId;
import wardrobe.domain.collection.CollectionBook;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code /collections} over real HTTP, every body validated against {@code api/openapi.yaml}: the three seeds, a
 * count that is the length of the items, create then open, a name taken ignoring case, a bad name, an unknown id.
 * Creates collections, so the context is not shared with other tests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CollectionsApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    CollectionBook book;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void theListHasTheSeedsWithCountsAndPreviews() throws Exception {
        HttpResponse<String> res = get("/collections");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode list = json.readTree(res.body());
        assertTrue(list.isArray(), res.body());
        for (JsonNode summary : list) {
            assertValid("CollectionSummary", summary);
        }

        JsonNode office = find(list, "ofis");
        assertEquals("Офис", office.get("name").asString());
        assertEquals(List.of("white-shirt", "navy-trousers", "beige-coat"), ids(office.get("preview")));
        assertEquals(List.of("blue-jeans", "striped-tee", "white-sneakers"),
                ids(find(list, "vykhodnye").get("preview")));
        assertEquals(List.of("striped-tee", "green-dress"), ids(find(list, "leto").get("preview")));
        assertEquals(List.of("ofis", "vykhodnye", "leto"), ids(list).subList(0, 3), "seed order");

        for (JsonNode summary : list) {
            JsonNode one = json.readTree(get("/collections/" + summary.get("id").asString()).body());
            assertEquals(one.get("items").size(), summary.get("count").asInt(), "count of " + summary);
            assertEquals(ids(one.get("items")).subList(0, Math.min(4, one.get("items").size())),
                    ids(summary.get("preview")), "preview of " + summary);
        }
    }

    @Test
    void thePreviewIsTheFirstFourItemsInCollectionOrder() throws Exception {
        var big = book.create("Пять вещей");
        List<String> order = List.of("green-dress", "white-shirt", "beige-coat", "striped-tee", "navy-trousers");
        for (String item : order) {
            book.addItem(big.id(), new ItemId(item));
        }

        JsonNode list = json.readTree(get("/collections").body());
        JsonNode summary = find(list, big.id().value());
        assertValid("CollectionSummary", summary);
        assertEquals(5, summary.get("count").asInt(), summary.toString());
        assertEquals(order.subList(0, 4), ids(summary.get("preview")), "preview of " + summary);

        JsonNode one = json.readTree(get("/collections/" + big.id().value()).body());
        assertEquals(order, ids(one.get("items")));
    }

    @Test
    void oneCollectionHasItsItemsInOrder() throws Exception {
        HttpResponse<String> res = get("/collections/vykhodnye");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode weekend = json.readTree(res.body());
        assertValid("Collection", weekend);
        assertEquals("Выходные", weekend.get("name").asString());
        assertEquals(List.of("blue-jeans", "striped-tee", "white-sneakers"), ids(weekend.get("items")));
        assertEquals("IN_WASH", weekend.get("items").get(0).get("status").asString());
    }

    @Test
    void aCreatedCollectionCanBeOpenedAndIsListed() throws Exception {
        HttpResponse<String> res = post("/collections", "{\"name\": \"  Дача  \"}");
        assertEquals(201, res.statusCode(), res.body());
        JsonNode created = json.readTree(res.body());
        assertValid("Collection", created);
        assertEquals("dacha", created.get("id").asString());
        assertEquals("Дача", created.get("name").asString(), "trimmed");
        assertEquals(0, created.get("items").size());
        assertEquals("/collections/dacha", URI.create(res.headers().firstValue("Location").orElseThrow()).getPath());

        HttpResponse<String> opened = get("/collections/dacha");
        assertEquals(200, opened.statusCode(), opened.body());
        assertEquals(created, json.readTree(opened.body()));

        JsonNode listed = find(json.readTree(get("/collections").body()), "dacha");
        assertEquals(0, listed.get("count").asInt());
        assertEquals(0, listed.get("preview").size());
    }

    @Test
    void aNameTakenIgnoringCaseIsAConflict() throws Exception {
        HttpResponse<String> res = post("/collections", "{\"name\": \"офис\"}");
        assertError(res, 409, "DUPLICATE_NAME");
        assertEquals(1, ids(json.readTree(get("/collections").body())).stream().filter("ofis"::equals).count());
    }

    @Test
    void aBadNameOrBodyIsABadRequest() throws Exception {
        for (String body : List.of("{\"name\": \"   \"}", "{\"name\": \"" + "я".repeat(41) + "\"}", "{}",
                "{\"name\": null}")) {
            JsonNode error = assertError(post("/collections", body), 400, "BAD_REQUEST");
            assertEquals("[\"name\"]", json.writeValueAsString(error.get("fields")), body);
        }
        assertError(post("/collections", "not json"), 400, "BAD_REQUEST");
        assertEquals(201, post("/collections", "{\"name\": \"" + "я".repeat(40) + "\"}").statusCode(), "40 is allowed");
    }

    @Test
    void anUnknownIdIsNotFound() throws Exception {
        assertError(get("/collections/no-such-collection"), 404, "UNKNOWN_COLLECTION");
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode assertError(HttpResponse<String> res, int status, String code) throws Exception {
        assertEquals(status, res.statusCode(), res.body());
        JsonNode error = json.readTree(res.body());
        assertValid("Error", error);
        assertEquals(code, error.get("code").asString(), res.body());
        return error;
    }

    private void assertValid(String schemaName, JsonNode node) {
        Schema schema = SCHEMAS.getSchema(
                SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + schemaName));
        List<Error> errors = schema.validate(json.writeValueAsString(node), InputFormat.JSON);
        assertTrue(errors.isEmpty(), schemaName + " violated: " + errors + " in " + node);
    }

    private static List<String> ids(JsonNode array) {
        List<String> ids = new ArrayList<>();
        array.forEach(node -> ids.add(node.get("id").asString()));
        return ids;
    }

    private static JsonNode find(JsonNode array, String id) {
        for (JsonNode node : array) {
            if (id.equals(node.get("id").asString())) {
                return node;
            }
        }
        throw new AssertionError("no " + id + " in " + array);
    }
}
