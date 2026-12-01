package wardrobe.app.web;

import java.util.Arrays;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import wardrobe.domain.suggest.ItemNotClean;

/**
 * Errors of {@link SuggestionsController} that {@link ApiErrors} lacks, as the contract's {@code Error}: an item that
 * is not clean asked to anchor outfits → 409 {@code ITEM_NOT_CLEAN} with the domain's own message; a parameter that is
 * not of its type (limit or celsius not a whole number, an unknown occasion, rain or snow not a boolean) → 400 naming
 * the parameter. Ordered before {@link ApiErrors}, whose type-mismatch message is about statuses. Unknown item (404)
 * and the range errors ({@code StatusController.BadRequest}, 400) stay in {@link ApiErrors}.
 */
@RestControllerAdvice(assignableTypes = SuggestionsController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SuggestionErrors {

    static final String ITEM_NOT_CLEAN = "ITEM_NOT_CLEAN";

    @ExceptionHandler(ItemNotClean.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorView itemNotClean(ItemNotClean e) {
        return new ErrorView(ITEM_NOT_CLEAN, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badParameter(MethodArgumentTypeMismatchException e) {
        Class<?> type = e.getRequiredType();
        String expected;
        if (type != null && type.isEnum()) {
            expected = "one of " + String.join(", ",
                    Arrays.stream(type.getEnumConstants()).map(c -> ((Enum<?>) c).name()).toList());
        } else if (type == Boolean.class || type == boolean.class) {
            expected = "true or false";
        } else {
            expected = "a whole number";
        }
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getName() + " must be " + expected);
    }
}
