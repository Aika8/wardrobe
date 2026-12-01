package wardrobe.app.web;

import java.util.Arrays;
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
 * Errors of {@link TodayController} as the contract's {@code Error}, code {@code BAD_REQUEST}, each message naming the
 * parameter: occasion or celsius absent; a parameter not of its type (an unknown occasion, celsius not a whole number,
 * rain or snow not a boolean); celsius outside the range {@link Weather} accepts (its own message). Ordered before
 * {@link ApiErrors}, whose type-mismatch message is about statuses.
 */
@RestControllerAdvice(assignableTypes = TodayController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TodayErrors {

    @ExceptionHandler(MissingServletRequestParameterException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView missing(MissingServletRequestParameterException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getParameterName() + " is required");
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
            expected = "a whole number of degrees from " + Weather.MIN_CELSIUS + " to " + Weather.MAX_CELSIUS;
        }
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getName() + " must be " + expected);
    }

    /** Only {@link Weather}'s range check throws this here; its message starts with "celsius:". */
    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView outOfRange(IllegalArgumentException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the parameter " + e.getMessage());
    }
}
