package wardrobe.app.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import wardrobe.domain.trip.TripRefused;

/**
 * Errors of {@code /trips/*} that {@link ApiErrors} does not word for them, as the contract's {@code Error}: a move
 * {@link TripRefused} by the domain → 409 {@code ILLEGAL_STATUS_CHANGE} with every problem in the message; a move the
 * domain rejects as malformed ({@link IllegalArgumentException} from {@code TripMoves}: no items, an id twice, a
 * return status other than CLEAN or IN_WASH) and an unreadable body → 400 {@code BAD_REQUEST}. An unknown id is 404
 * and a blank id 400, both through {@link ApiErrors}. Scoped to {@link TripMovesController} only.
 */
@RestControllerAdvice(assignableTypes = TripMovesController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TripErrors {

    @ExceptionHandler(TripRefused.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorView refused(TripRefused e) {
        return new ErrorView(ErrorView.ILLEGAL_STATUS_CHANGE, e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView malformed(IllegalArgumentException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"items\": [\"white-shirt\"]} to"
                + " depart, or {\"items\": [{\"id\": \"white-shirt\", \"status\": \"IN_WASH\"}]} to return, with"
                + " status CLEAN or IN_WASH");
    }
}
