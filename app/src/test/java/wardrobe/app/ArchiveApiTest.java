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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@code POST /items/{id}/archive}, {@code GET /archive} and {@code POST /archive/{id}/restore} over real HTTP,
 * every body checked against the contract ({@code api/openapi.yaml}). Every test may change the seed catalogue, so
 * the context is thrown away after each one.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ArchiveApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema ITEM = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Item"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void archivedItemLeavesTheItemsAndComesBackAtTheEndOnRestore() throws Exception {
        assertEquals(List.of(), archiveIds());

        HttpResponse<String> archived = post("/items/white-shirt/archive");
        assertEquals(200, archived.statusCode(), archived.body());
        JsonNode item = valid(ITEM, archived.body());
        assertEquals("white-shirt", item.get("id").asString());
        assertEquals("CLEAN", item.get("status").asString());

        assertTrue(!itemIds().contains("white-shirt"), "still listed in /items");
        assertEquals(404, get("/items/white-shirt").statusCode());
        assertEquals(List.of("white-shirt"), archiveIds());

        HttpResponse<String> restored = post("/archive/white-shirt/restore");
        assertEquals(200, restored.statusCode(), restored.body());
        JsonNode back = valid(ITEM, restored.body());
        assertEquals("white-shirt", back.get("id").asString());
        assertEquals("CLEAN", back.get("status").asString());

        List<String> ids = itemIds();
        assertEquals("white-shirt", ids.get(ids.size() - 1), "restored item goes to the end: " + ids);
        assertEquals(200, get("/items/white-shirt").statusCode());
        assertEquals(List.of(), archiveIds());
    }

    @Test
    void theItemKeepsItsStatusThroughArchiveAndRestore() throws Exception {
        for (String[] idAndStatus : List.of(new String[] {"green-dress", "ON_TRIP"},
                new String[] {"blue-jeans", "IN_WASH"}, new String[] {"beige-coat", "IN_REPAIR"})) {
            String id = idAndStatus[0];
            String status = idAndStatus[1];

            HttpResponse<String> archived = post("/items/" + id + "/archive");
            assertEquals(200, archived.statusCode(), archived.body());
            assertEquals(status, valid(ITEM, archived.body()).get("status").asString(), id);
            assertEquals(status, ItemsApiTest.find(archive(), id).get("status").asString(), id);

            HttpResponse<String> restored = post("/archive/" + id + "/restore");
            assertEquals(200, restored.statusCode(), restored.body());
            assertEquals(status, valid(ITEM, restored.body()).get("status").asString(), id);
            HttpResponse<String> listed = get("/items/" + id);
            assertEquals(200, listed.statusCode(), listed.body());
            assertEquals(status, valid(ITEM, listed.body()).get("status").asString(), id);
        }
    }

    @Test
    void archiveListsItemsInArchiveOrder() throws Exception {
        for (String id : List.of("striped-tee", "navy-trousers", "white-sneakers")) {
            assertEquals(200, post("/items/" + id + "/archive").statusCode(), id);
        }

        assertEquals(List.of("striped-tee", "navy-trousers", "white-sneakers"), archiveIds());
    }

    @Test
    void archivingTwiceIs404TheSecondTime() throws Exception {
        assertEquals(200, post("/items/navy-trousers/archive").statusCode());

        HttpResponse<String> again = post("/items/navy-trousers/archive");

        assertUnknown(again, "navy-trousers");
        assertEquals(List.of("navy-trousers"), archiveIds());
    }

    @Test
    void unknownIdsAre404AndChangeNothing() throws Exception {
        List<String> before = itemIds();

        assertUnknown(post("/items/no-such-item/archive"), "no-such-item");
        assertUnknown(post("/archive/no-such-item/restore"), "no-such-item");
        assertUnknown(post("/archive/white-shirt/restore"), "white-shirt"); // active, not archived

        assertEquals(before, itemIds());
        assertEquals(List.of(), archiveIds());
    }

    @Test
    void blankIdIs400() throws Exception {
        for (String path : List.of("/items/%20/archive", "/archive/%20/restore")) {
            HttpResponse<String> res = post(path);

            assertEquals(400, res.statusCode(), path + " → " + res.body());
            assertEquals("BAD_REQUEST", valid(ERROR, res.body()).get("code").asString(), path);
        }
    }

    void assertUnknown(HttpResponse<String> res, String id) throws Exception {
        assertEquals(404, res.statusCode(), res.body());
        JsonNode error = valid(ERROR, res.body());
        assertEquals("UNKNOWN_ITEM", error.get("code").asString());
        assertTrue(error.get("message").asString().contains(id), res.body());
    }

    HttpResponse<String> post(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
    }

    HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    /** {@code GET /archive}, each element checked against {@code Item}. */
    JsonNode archive() throws Exception {
        HttpResponse<String> res = get("/archive");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode array = json.readTree(res.body());
        assertTrue(array.isArray(), res.body());
        for (JsonNode item : array) {
            valid(ITEM, json.writeValueAsString(item));
        }
        return array;
    }

    List<String> archiveIds() throws Exception {
        return ids(archive());
    }

    List<String> itemIds() throws Exception {
        HttpResponse<String> res = get("/items");
        assertEquals(200, res.statusCode(), res.body());
        return ids(json.readTree(res.body()));
    }

    static List<String> ids(JsonNode array) {
        List<String> ids = new ArrayList<>();
        for (JsonNode item : array) {
            ids.add(item.get("id").asString());
        }
        return ids;
    }

    JsonNode valid(Schema schema, String body) throws Exception {
        List<Error> errors = schema.validate(body, InputFormat.JSON);
        assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + body);
        return json.readTree(body);
    }
}
