package wardrobe.app.web;

import java.beans.PropertyEditorSupport;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * A boolean in a query is exactly {@code true} or {@code false}, as the contract says ({@code api/openapi.yaml}:
 * "rain or snow is not a boolean" → 400). Spring's own binding also takes {@code yes}, {@code on}, {@code 1} and
 * their opposites, in any case; this refuses them, so the binding fails with a type mismatch that the existing
 * advices ({@link WeatherErrors}, {@link TodayErrors}, {@link SuggestionErrors}) answer with 400 {@code Error}.
 *
 * <p>An editor, not a {@code Converter}: when a converter fails, Spring's binder quietly falls back to its tolerant
 * default {@code CustomBooleanEditor}, so a strict converter alone changes nothing. A custom editor for the type is
 * used instead of both.
 */
@ControllerAdvice
public class StrictQuery {

    @InitBinder
    public void strictBooleans(WebDataBinder binder) {
        binder.registerCustomEditor(Boolean.class, new StrictBoolean());
        binder.registerCustomEditor(boolean.class, new StrictBoolean());
    }

    static final class StrictBoolean extends PropertyEditorSupport {
        @Override
        public void setAsText(String text) {
            setValue(switch (text) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                case null, default -> throw new IllegalArgumentException("not a boolean: " + text);
            });
        }
    }
}
