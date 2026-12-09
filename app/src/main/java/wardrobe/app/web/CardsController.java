package wardrobe.app.web;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import wardrobe.app.web.CardDraftView.ParsedCardView;
import wardrobe.domain.card.CardParser;

/**
 * REST adapter: a model answer, pasted as text, read into a card draft with its doubts (contract:
 * {@code api/openapi.yaml}, {@code POST /cards/parse}). Calls {@link CardParser#read} and maps the result with
 * {@link CardDraftView}; it decides nothing and stores nothing.
 */
@RestController
public class CardsController {

    /** The longest answer read, in characters (schema {@code CardParseRequest}). */
    static final int MAX_ANSWER = 10_000;

    /** Request body, schema {@code CardParseRequest}. */
    public record ParseRequest(String answer) {}

    @PostMapping("/cards/parse")
    public ParsedCardView parse(@RequestBody ParseRequest body) {
        if (body.answer() == null) {
            throw new StatusController.BadRequest("answer: the body must give the model answer as a string");
        }
        // Characters as JSON Schema's maxLength counts them: code points, not UTF-16 units.
        if (body.answer().codePointCount(0, body.answer().length()) > MAX_ANSWER) {
            throw new StatusController.BadRequest("answer: at most " + MAX_ANSWER + " characters");
        }
        return ParsedCardView.of(CardParser.read(body.answer()));
    }
}
