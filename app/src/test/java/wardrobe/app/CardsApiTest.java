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
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import wardrobe.domain.card.CardParser;
import wardrobe.domain.card.Doubt;
import wardrobe.domain.card.ParsedCard;

/**
 * {@code POST /cards/parse} over real HTTP with invented answers written inline (the domain's card fixtures are not on
 * this module's classpath): a clean answer gives no doubts, a garbled colour stays {@code UNKNOWN} with an
 * {@code UNREADABLE} doubt, an empty answer leaves every field unknown with one doubt per key. The doubts are
 * {@link CardParser#read}'s own, in its order. Every request and answer is checked against the contract
 * ({@code api/openapi.yaml}). A missing, null or over-long answer is 400. Nothing is stored.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CardsApiTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());
    static final Schema REQUEST =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/CardParseRequest"));
    static final Schema PARSED =
            SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/ParsedCard"));
    static final Schema ERROR = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/Error"));

    static final String CLEAN = """
            type: top
            colour: Blue
            pattern: striped
            fabric: cotton
            seasons: summer, spring
            formality: smart_casual
            name:  Blue striped shirt\s
            """;

    static final String GARBLED = """
            Here is the card:
            ```
            type: dress
            colour: blueish ?
            pattern: floral
            fabric: silk
            seasons: summer
            formality: casual
            name: Summer dress
            ```
            """;

    static final List<String> KEYS = List.of("type", "colour", "pattern", "fabric", "seasons", "formality", "name");

    @LocalServerPort
    int port;

    @Autowired
    JsonMapper json;

    final HttpClient http = HttpClient.newHttpClient();

    @Test
    void aCleanAnswerGivesTheWholeCardAndNoDoubts() throws Exception {
        JsonNode body = parse(CLEAN);

        JsonNode draft = body.get("draft");
        assertEquals("Blue striped shirt", draft.get("name").asString());
        assertEquals("TOP", draft.get("type").asString());
        assertEquals("BLUE", draft.get("colour").asString());
        assertEquals("STRIPED", draft.get("pattern").asString());
        assertEquals("COTTON", draft.get("fabric").asString());
        assertEquals(List.of("SPRING", "SUMMER"), strings(draft.get("seasons")), "enum order, not answer order");
        assertEquals("SMART_CASUAL", draft.get("formality").asString());
        assertTrue(body.get("doubts").isEmpty(), body.toString());
    }

    @Test
    void aGarbledColourStaysUnknownWithAnUnreadableDoubt() throws Exception {
        JsonNode body = parse(GARBLED);

        JsonNode draft = body.get("draft");
        assertEquals("UNKNOWN", draft.get("colour").asString(), body.toString());
        assertEquals("DRESS", draft.get("type").asString());
        assertEquals("FLORAL", draft.get("pattern").asString());
        assertEquals(1, body.get("doubts").size(), body.toString());
        JsonNode doubt = body.get("doubts").get(0);
        assertEquals("colour", doubt.get("key").asString());
        assertEquals("blueish ?", doubt.get("raw").asString());
        assertEquals("UNREADABLE", doubt.get("why").asString());
    }

    @Test
    void anEmptyAnswerLeavesEveryFieldUnknownWithOneDoubtPerKey() throws Exception {
        JsonNode body = parse("");

        JsonNode draft = body.get("draft");
        assertTrue(draft.get("name").isNull(), draft.toString());
        assertTrue(draft.get("type").isNull(), draft.toString());
        assertTrue(draft.get("formality").isNull(), draft.toString());
        assertEquals("UNKNOWN", draft.get("colour").asString());
        assertEquals("UNKNOWN", draft.get("pattern").asString());
        assertEquals("UNKNOWN", draft.get("fabric").asString());
        assertTrue(draft.get("seasons").isEmpty(), draft.toString());
        List<String> keys = new ArrayList<>();
        for (JsonNode doubt : body.get("doubts")) {
            keys.add(doubt.get("key").asString());
            assertEquals("MISSING", doubt.get("why").asString(), doubt.toString());
        }
        assertEquals(KEYS.stream().sorted().toList(), keys.stream().sorted().toList(), body.toString());
        assertEquals(KEYS.size(), keys.size(), "one doubt per key: " + body);
    }

    @Test
    void theDoubtsAreTheParsersOwnInItsOrder() throws Exception {
        String conflicting = CLEAN + "colour: red\nfabric:\n";
        for (String answer : List.of(CLEAN, GARBLED, "", conflicting)) {
            ParsedCard expected = CardParser.read(answer);
            JsonNode doubts = parse(answer).get("doubts");
            assertEquals(expected.doubts().size(), doubts.size(), answer + " → " + doubts);
            for (int i = 0; i < doubts.size(); i++) {
                Doubt d = expected.doubts().get(i);
                assertEquals(d.key(), doubts.get(i).get("key").asString());
                assertEquals(d.raw(), doubts.get(i).get("raw").asString());
                assertEquals(d.why().name(), doubts.get(i).get("why").asString());
            }
        }
        JsonNode conflict = parse(conflicting).get("doubts").get(0);
        assertEquals("CONFLICTING", conflict.get("why").asString(), conflict.toString());
    }

    @Test
    void anAnswerOfTheLongestLengthIsRead() throws Exception {
        String answer = CLEAN + "x".repeat(10_000 - CLEAN.length());
        assertEquals(10_000, answer.length());

        assertTrue(parse(answer).get("doubts").isEmpty());
    }

    @Test
    void badBodiesAre400() throws Exception {
        String tooLong = json.writeValueAsString(Map.of("answer", "x".repeat(10_001)));
        assertFalse(REQUEST.validate(tooLong, InputFormat.JSON).isEmpty(), "over-long is against the contract too");
        assertFalse(REQUEST.validate("{}", InputFormat.JSON).isEmpty(), "a missing answer is against the contract too");
        for (String body : List.of(tooLong, "{}", "{\"answer\": null}", "not json", "")) {
            HttpResponse<String> res = post(body);
            assertEquals(400, res.statusCode(), body.length() > 80 ? "over-long" : body + " → " + res.body());
            List<Error> errors = ERROR.validate(res.body(), InputFormat.JSON);
            assertTrue(errors.isEmpty(), "contract violated: " + errors + " in " + res.body());
            assertEquals("BAD_REQUEST", json.readTree(res.body()).get("code").asString());
        }
    }

    JsonNode parse(String answer) throws Exception {
        String request = json.writeValueAsString(Map.of("answer", answer));
        List<Error> requestErrors = REQUEST.validate(request, InputFormat.JSON);
        assertTrue(requestErrors.isEmpty(), "CardParseRequest violated: " + requestErrors + " in " + request);
        HttpResponse<String> res = post(request);
        assertEquals(200, res.statusCode(), request + " → " + res.body());
        List<Error> errors = PARSED.validate(res.body(), InputFormat.JSON);
        assertTrue(errors.isEmpty(), "ParsedCard violated: " + errors + " in " + res.body());
        return json.readTree(res.body());
    }

    HttpResponse<String> post(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/cards/parse"))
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
