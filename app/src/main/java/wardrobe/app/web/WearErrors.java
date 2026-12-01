package wardrobe.app.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import wardrobe.domain.wear.WearRefused;

/**
 * Errors of {@code /wear} that {@link ApiErrors} does not word for it, as the contract's {@code Error}, code
 * {@code BAD_REQUEST}: a log {@link WearRefused} by the domain (its own message: a day after today, no items, an id
 * twice) and an unreadable body, answered with an example. A bad day or a blank id comes as
 * {@link StatusController.BadRequest} and an unknown id as 404, both through {@link ApiErrors}.
 */
@RestControllerAdvice(assignableTypes = WearController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class WearErrors {

    @ExceptionHandler(WearRefused.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView refused(WearRefused e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"on\": \"2026-11-26\", \"items\":"
                + " [\"white-shirt\", \"navy-trousers\"]}; on may be left out for today");
    }
}
