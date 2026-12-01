package wardrobe.app.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Errors of {@code POST /outfits/fit} that {@link ApiErrors} does not word for it, as the contract's {@code Error},
 * code {@code BAD_REQUEST}: an unreadable body, answered with an example that shows the occasion and the weather.
 * An empty list, a blank id, a bad occasion and an incomplete or out-of-range weather come as
 * {@link StatusController.BadRequest} and an unknown id as 404, both through {@link ApiErrors}.
 */
@RestControllerAdvice(assignableTypes = FitController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FitErrors {

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"items\": [\"white-shirt\","
                + " \"navy-trousers\"], \"occasion\": \"OFFICE\", \"weather\": {\"celsius\": -5, \"rain\": false,"
                + " \"snow\": false}}; occasion and weather may be left out");
    }
}
