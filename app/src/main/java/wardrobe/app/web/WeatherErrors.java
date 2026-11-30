package wardrobe.app.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import wardrobe.domain.weather.Weather;

/**
 * Errors of {@code GET /weather/needs} as the contract's {@code Error}, code {@code BAD_REQUEST}, each message naming
 * the parameter: celsius absent, not a whole number, or outside the range {@link Weather} accepts (its own message);
 * rain or snow not a boolean. Ordered before {@link ApiErrors}, whose type-mismatch message is about statuses.
 */
@RestControllerAdvice(assignableTypes = WeatherController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class WeatherErrors {

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView missing(MissingServletRequestParameterException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getParameterName()
                + " is required: a whole number of degrees from " + Weather.MIN_CELSIUS + " to " + Weather.MAX_CELSIUS);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badParameter(MethodArgumentTypeMismatchException e) {
        if ("celsius".equals(e.getName())) {
            return new ErrorView(ErrorView.BAD_REQUEST, "the parameter celsius must be a whole number of degrees from "
                    + Weather.MIN_CELSIUS + " to " + Weather.MAX_CELSIUS);
        }
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getName() + " must be true or false");
    }

    /** Only {@link Weather}'s range check throws this here; its message starts with "celsius:". */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView outOfRange(IllegalArgumentException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getMessage());
    }
}
