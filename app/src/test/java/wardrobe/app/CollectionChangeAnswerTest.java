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
import java.util.Optional;
import java.util.function.UnaryOperator;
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
import wardrobe.app.catalog.InMemoryCollectionStore;
import wardrobe.domain.ItemId;
import wardrobe.domain.collection.CollectionId;
import wardrobe.domain.collection.CollectionStore;
import wardrobe.domain.collection.ItemCollection;

/**
 * A change of a collection is answered from the collection the change produced, not from a second read of the store:
 * with a store that deletes the collection right after each successful {@code update} or {@code rename} (a racing
 * {@code DELETE}), the change still answers 200 with the changed collection, valid against {@code Collection}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CollectionChangeAnswerTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final CollectionId OFIS = new CollectionId("ofis");

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    @Autowired
    CollectionStore store;

    final HttpClient http = HttpClient.newHttpClient();

    /** Each change deletes «Офис»; put the seed back before every test. */
    @BeforeEach
    void seedOfis() {
        store.save(new ItemCollection(OFIS, "Офис",
                List.of(new ItemId("white-shirt"), new ItemId("navy-trousers"), new ItemId("beige-coat"))));
    }

    @Test
    void addAnswersTheAddedItemThoughTheCollectionIsDeletedRightAfter() throws Exception {
        JsonNode body = assertChanged(send("PUT", "/collections/ofis/items/blue-jeans", null));
        assertEquals(List.of("white-shirt", "navy-trousers", "beige-coat", "blue-jeans"), ids(body.get("items")));
        assertGone();
    }

    @Test
    void removeAnswersWithoutTheItemThoughTheCollectionIsDeletedRightAfter() throws Exception {
        JsonNode body = assertChanged(send("DELETE", "/collections/ofis/items/white-shirt", null));
        assertEquals(List.of("navy-trousers", "beige-coat"), ids(body.get("items")));
        assertGone();
    }

    @Test
    void renameAnswersTheNewNameThoughTheCollectionIsDeletedRightAfter() throws Exception {
        JsonNode body = assertChanged(send("PUT", "/collections/ofis", "{\"name\": \"Работа\"}"));
        assertEquals("Работа", body.get("name").asString());
        assertEquals(List.of("white-shirt", "navy-trousers", "beige-coat"), ids(body.get("items")));
        assertGone();
    }

    private JsonNode assertChanged(HttpResponse<String> res) {
        assertEquals(200, res.statusCode(), res.body());
        JsonNode body = json.readTree(res.body());
        assertValid("Collection", body);
        assertEquals("ofis", body.get("id").asString());
        return body;
    }

    /** The racing delete did happen: the answer did not come from the store. */
    private void assertGone() throws Exception {
        assertEquals(404, send("GET", "/collections/ofis", null).statusCode());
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

    @TestConfiguration
    static class DeletingStore {
        /** A store where a {@code DELETE} always lands right after a successful update or rename. */
        @Bean
        @Primary
        CollectionStore deletingCollectionStore() {
            return new InMemoryCollectionStore() {
                @Override
                public Optional<ItemCollection> update(CollectionId id, UnaryOperator<ItemCollection> change) {
                    var result = super.update(id, change);
                    delete(id);
                    return result;
                }

                @Override
                public Optional<ItemCollection> rename(CollectionId id, String name) {
                    var result = super.rename(id, name);
                    delete(id);
                    return result;
                }
            };
        }
    }
}
