package wardrobe.app.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * JSON shape of an error, as in {@code api/openapi.yaml} (schema {@code Error}). {@code fields} names the request keys
 * that were wrong; it is left out of the JSON when empty.
 */
public record ErrorView(String code, String message, @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> fields) {
    static final String UNKNOWN_ITEM = "UNKNOWN_ITEM";
    static final String ILLEGAL_STATUS_CHANGE = "ILLEGAL_STATUS_CHANGE";
    static final String IMPOSSIBLE_OUTFIT = "IMPOSSIBLE_OUTFIT";
    static final String BAD_REQUEST = "BAD_REQUEST";
    static final String NOT_FOUND = "NOT_FOUND";
    static final String METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED";

    public ErrorView {
        fields = fields == null ? List.of() : List.copyOf(fields);
    }

    public ErrorView(String code, String message) {
        this(code, message, List.of());
    }
}
