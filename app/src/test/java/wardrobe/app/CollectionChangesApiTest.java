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
 * Changing a collection over real HTTP, every body validated against {@code api/openapi.yaml}: rename (and its
 * errors), add an item twice (one entry), remove (twice), delete then 404, and deleting a collection never touches
 * items. Each test creates its own collection, so the seeds stay as {@code CollectionsApiTest} expects; the context
 * is not shared with other tests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CollectionChangesApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void renameKeepsTheIdAndItems() throws Exception {
        String id = create("Дорога");
        assertEquals(200, send("PUT", "/collections/" + id + "/items/white-shirt", null).statusCode());

        HttpResponse<String> res = send("PUT", "/collections/" + id, "{\"name\": \"  Поездка  \"}");
        assertEquals(200, res.statusCode(), res.body());
        JsonNode renamed = json.readTree(res.body());
        assertValid("Collection", renamed);
        assertEquals(id, renamed.get("id").asString(), "the id stays");
        assertEquals("Поездка", renamed.get("name").asString(), "trimmed");
        assertEquals(List.of("white-shirt"), ids(renamed.get("items")));
        assertEquals(renamed, json.readTree(send("GET", "/collections/" + id, null).body()));

        HttpResponse<String> sameInOtherCase = send("PUT", "/collections/" + id, "{\"name\": \"поездка\"}");
        assertEquals(200, sameInOtherCase.statusCode(), sameInOtherCase.body());
        assertEquals("поездка", json.readTree(sameInOtherCase.body()).get("name").asString());
    }

    @Test
    void renameHasTheErrorsOfCreate() throws Exception {
        String id = create("Спорт");
        assertError(send("PUT", "/collections/" + id, "{\"name\": \"ОФИС\"}"), 409, "DUPLICATE_NAME");
        for (String body : List.of("{\"name\": \"   \"}", "{\"name\": \"" + "я".repeat(41) + "\"}", "{}",
                "{\"name\": null}")) {
            JsonNode error = assertError(send("PUT", "/collections/" + id, body), 400, "BAD_REQUEST");
            assertEquals("[\"name\"]", json.writeValueAsString(error.get("fields")), body);
        }
        assertError(send("PUT", "/collections/" + id, "not json"), 400, "BAD_REQUEST");
        assertEquals("Спорт", json.readTree(send("GET", "/collections/" + id, null).body()).get("name").asString(),
                "a refused rename changes nothing");
        assertError(send("PUT", "/collections/no-such-collection", "{\"name\": \"Новое\"}"), 404,
                "UNKNOWN_COLLECTION");
    }

    @Test
    void addTwiceIsOneEntryAndRemoveTwiceChangesNothing() throws Exception {
        String id = create("Вечер");
        HttpResponse<String> first = send("PUT", "/collections/" + id + "/items/green-dress", null);
        assertEquals(200, first.statusCode(), first.body());
        assertValid("Collection", json.readTree(first.body()));
        assertEquals(200, send("PUT", "/collections/" + id + "/items/beige-coat", null).statusCode());

        HttpResponse<String> again = send("PUT", "/collections/" + id + "/items/green-dress", null);
        assertEquals(200, again.statusCode(), again.body());
        JsonNode twice = json.readTree(again.body());
        assertValid("Collection", twice);
        assertEquals(List.of("green-dress", "beige-coat"), ids(twice.get("items")), "one entry, in place");

        HttpResponse<String> removed = send("DELETE", "/collections/" + id + "/items/green-dress", null);
        assertEquals(200, removed.statusCode(), removed.body());
        JsonNode without = json.readTree(removed.body());
        assertValid("Collection", without);
        assertEquals(List.of("beige-coat"), ids(without.get("items")));

        HttpResponse<String> removedAgain = send("DELETE", "/collections/" + id + "/items/green-dress", null);
        assertEquals(200, removedAgain.statusCode(), removedAgain.body());
        assertEquals(without, json.readTree(removedAgain.body()), "not there → unchanged");
        assertEquals(200, send("GET", "/items/green-dress", null).statusCode(), "the item stays in the wardrobe");
    }

    @Test
    void unknownCollectionOrItemIsNotFound() throws Exception {
        String id = create("Пустая");
        assertError(send("PUT", "/collections/" + id + "/items/no-such-item", null), 404, "UNKNOWN_ITEM");
        assertEquals(0, json.readTree(send("GET", "/collections/" + id, null).body()).get("items").size());
        assertError(send("PUT", "/collections/no-such-collection/items/white-shirt", null), 404,
                "UNKNOWN_COLLECTION");
        assertError(send("DELETE", "/collections/no-such-collection/items/white-shirt", null), 404,
                "UNKNOWN_COLLECTION");
        assertError(send("DELETE", "/collections/no-such-collection", null), 404, "UNKNOWN_COLLECTION");
    }

    @Test
    void deleteThenNotFoundAndEveryItemStays() throws Exception {
        List<String> before = ids(json.readTree(send("GET", "/items", null).body()));
        String id = create("Удалить");
        for (String item : List.of("white-shirt", "blue-jeans", "striped-tee")) {
            assertEquals(200, send("PUT", "/collections/" + id + "/items/" + item, null).statusCode());
        }

        HttpResponse<String> res = send("DELETE", "/collections/" + id, null);
        assertEquals(204, res.statusCode(), res.body());
        assertTrue(res.body().isEmpty(), res.body());

        assertError(send("GET", "/collections/" + id, null), 404, "UNKNOWN_COLLECTION");
        assertTrue(!ids(json.readTree(send("GET", "/collections", null).body())).contains(id), "no longer listed");
        assertError(send("DELETE", "/collections/" + id, null), 404, "UNKNOWN_COLLECTION");
        assertEquals(before, ids(json.readTree(send("GET", "/items", null).body())), "every item stays");
    }

    private String create(String name) throws Exception {
        HttpResponse<String> res = send("POST", "/collections", "{\"name\": \"" + name + "\"}");
        assertEquals(201, res.statusCode(), res.body());
        return json.readTree(res.body()).get("id").asString();
    }

    private HttpResponse<String> send(String method, String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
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
}
