package wardrobe.app;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The contract of suggestions, occasions and weather ({@code api/openapi.yaml}) before any endpoint serves it:
 * hand-written example bodies validate against each new schema, and broken ones do not.
 */
class SuggestionContractTest {

    static final SchemaRegistry SCHEMAS = SchemaRegistry.withDialect(Dialects.getOpenApi31());

    static final String SHIRT = """
            {"id":"white-shirt","name":"White shirt","type":"TOP","colour":"WHITE","pattern":"PLAIN",
             "fabric":"COTTON","seasons":["SPRING","SUMMER"],"formality":"SMART_CASUAL","status":"CLEAN",
             "next":["IN_WASH","IN_REPAIR","ON_TRIP"]}""";
    static final String TROUSERS = """
            {"id":"grey-trousers","name":"Grey trousers","type":"BOTTOM","colour":"GREY","pattern":"PLAIN",
             "fabric":"WOOL","seasons":["SPRING","AUTUMN"],"formality":"SMART_CASUAL","status":"CLEAN",
             "next":["IN_WASH","IN_REPAIR","ON_TRIP"]}""";
    static final String WHY = """
            {"rule":"FORMALITY","goes":true,"code":"SAME_ITEM","items":["white-shirt","grey-trousers"],
             "reason":"Both items are smart casual."}""";
    static final String CHECK = """
            {"check":"COMPLETE","goes":true,"code":"COMPLETE","items":["white-shirt","grey-trousers"],
             "reason":"A top, a bottom and shoes."}""";
    static final String SCORE = """
            {"criterion":"SAME_FORMALITY","earned":true,"points":2,"reason":"Every item is smart casual."}""";
    static final String SUGGESTION = """
            {"items":[%s,%s],"score":2,"scoreLines":[%s],"checks":[%s],"why":[%s]}"""
            .formatted(SHIRT, TROUSERS, SCORE, CHECK, WHY);

    @Test
    void goodExamplesValidate() {
        valid("SuggestResult", """
                {"suggestions":[%s],"candidatesTried":12,
                 "rejections":[{"check":"ACCENTS","code":"TOO_MANY_ACCENTS","count":3}],"missing":[]}"""
                .formatted(SUGGESTION));
        valid("SuggestResult", """
                {"suggestions":[],"candidatesTried":0,
                 "rejections":[{"check":"PREFILTER","code":"NOT_CLEAN","count":4},
                               {"check":"COMPLETE","code":"NO_OUTFIT","count":1}],
                 "missing":["SHOES","BOTTOM"]}""");
        valid("Suggestion", SUGGESTION);
        valid("Occasion", "\"EVENING\"");
        valid("OccasionRange", """
                {"occasion":"OFFICE","min":"SMART_CASUAL","max":"FORMAL"}""");
        valid("Weather", """
                {"celsius":-60,"rain":false,"snow":true}""");
        valid("Weather", """
                {"celsius":60,"rain":true,"snow":false}""");
        valid("WeatherNeeds", """
                {"celsius":-5,"band":"COLD","seasons":["WINTER","AUTUMN"],"outerwear":"REQUIRED","snowShoes":true}""");
        valid("CheckName", "\"REPEAT\"");
        valid("CheckCode", "\"SHOES_NOT_FOR_SNOW\"");
        valid("CheckLine", CHECK);
        valid("ScoreLine", """
                {"criterion":"ONE_STATEMENT_PATTERN","earned":false,"points":0,"reason":"Two patterns compete."}""");
        valid("Rejection", """
                {"check":"OCCASION","code":"TOO_CASUAL","count":1}""");
        valid("FitRequest", """
                {"items":["white-shirt"]}""");
        valid("FitRequest", """
                {"items":["white-shirt","grey-trousers"],"occasion":"OFFICE",
                 "weather":{"celsius":18,"rain":false,"snow":false}}""");
        valid("FitAnswer", """
                {"ok":false,"checks":[%s,{"check":"SHOES","goes":false,"code":"MISSING_SHOES","items":[],
                 "reason":"There are no shoes."}],"why":[%s]}""".formatted(CHECK, WHY));
        valid("Error", """
                {"code":"ITEM_NOT_CLEAN","message":"The item is in the wash."}""");
    }

    @Test
    void badExamplesDoNot() {
        invalid("CheckLine", CHECK.replace("\"code\":\"COMPLETE\"", "\"code\":\"MAYBE\""));
        invalid("Rejection", """
                {"check":"ACCENTS","code":"MAYBE","count":1}""");
        invalid("Suggestion", SUGGESTION.replaceFirst("\\{\"items\"", "{\"extra\":1,\"items\""));
        invalid("Weather", """
                {"celsius":61,"rain":false,"snow":false}""");
        invalid("WeatherNeeds", """
                {"celsius":61,"band":"HOT","seasons":["SUMMER"],"outerwear":"NOT_WANTED","snowShoes":false}""");
        invalid("Error", """
                {"code":"SOMETHING_ELSE","message":"Unknown."}""");
        invalid("Rejection", """
                {"check":"ACCENTS","code":"FEW_ACCENTS","count":0}""");
        invalid("Suggestion", """
                {"items":[],"score":0,"scoreLines":[],"checks":[],"why":[]}""");
        invalid("SuggestResult", """
                {"suggestions":[],"candidatesTried":0,"rejections":[]}""");
        invalid("FitRequest", """
                {"items":[]}""");
        invalid("CheckLine", CHECK.replace("\"reason\":\"A top, a bottom and shoes.\"", "\"reason\":\"\""));
    }

    static List<Error> errors(String schemaName, String body) {
        Schema schema = SCHEMAS.getSchema(SchemaLocation.of("classpath:openapi.yaml#/components/schemas/" + schemaName));
        return schema.validate(body, InputFormat.JSON);
    }

    static void valid(String schemaName, String body) {
        List<Error> errors = errors(schemaName, body);
        assertTrue(errors.isEmpty(), schemaName + " violated: " + errors + " in " + body);
    }

    static void invalid(String schemaName, String body) {
        assertFalse(errors(schemaName, body).isEmpty(), schemaName + " accepted a bad body: " + body);
    }
}
