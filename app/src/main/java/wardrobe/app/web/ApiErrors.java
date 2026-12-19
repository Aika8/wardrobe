package wardrobe.app.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import org.apache.catalina.Host;
import org.apache.catalina.Valve;
import org.apache.catalina.connector.Request;
import org.apache.catalina.connector.Response;
import org.apache.catalina.core.StandardHost;
import org.apache.catalina.valves.ErrorReportValve;
import org.apache.coyote.ActionCode;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.stereotype.Component;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import wardrobe.domain.DuplicateItem;
import wardrobe.domain.IllegalStatusChange;
import wardrobe.domain.ItemCatalog;
import wardrobe.domain.ItemStatus;
import wardrobe.domain.UnknownItem;

/**
 * Domain and request errors as the contract's {@code Error {code, message}}: unknown item → 404, a change the
 * status table refuses → 409, an unreadable body or a status (in the body or the query) that is not one of the four
 * → 400; on {@code POST /avatar/dress} a structurally impossible outfit → 409 {@code IMPOSSIBLE_OUTFIT} and a bad
 * measurement or size → 400 naming the field; on {@code POST /outfits/check} and {@code POST /cards/parse} an
 * unreadable body → 400 with that path's own example (the status example is for the status path only); a body
 * sent as anything but JSON → 415 with code {@code BAD_REQUEST}; a path the API does not have → 404
 * {@code NOT_FOUND}; a method a path does not take → 405 {@code METHOD_NOT_ALLOWED}; a query string whose
 * percent-encoding is not valid UTF-8 (the container refuses it when a parameter is first read) → 400
 * {@code BAD_REQUEST}; other parameters the container cannot read keep the container's 4xx status (an
 * {@code application/x-www-form-urlencoded} body over the size limit → 413) with code {@code BAD_REQUEST} and a
 * message that does not blame the query string; on {@code POST /items} an id still taken after the domain's retries
 * ({@link DuplicateItem}) → 409 {@code DUPLICATE_NAME} without {@code fields} (the client sent no id). The 409 messages are the domain's
 * own ("item X cannot go from A to B"; the outfit's problems), so the wording lives in one place. An unknown id
 * that is in the archive keeps 404 {@code UNKNOWN_ITEM} but says so ("item X is in the archive; restore it first")
 * instead of "no item with id X".
 *
 * <p>Every error body — this advice's and the other {@code *Errors} advices' — is written as
 * {@code application/json} whatever the request's {@code Accept} says ({@link JsonErrors}), so an error keeps its
 * status instead of turning into a 500 when the client does not accept JSON.
 *
 * <p>A path the container itself refuses before Spring sees the request (an id with an encoded {@code /},
 * {@code \}, NUL or bytes that are not UTF-8) → 400 {@code BAD_REQUEST} as JSON too ({@link ContainerErrors}),
 * instead of the container's HTML page.
 */
@RestControllerAdvice
public class ApiErrors {

    private final ItemCatalog catalog;

    public ApiErrors(ItemCatalog catalog) {
        this.catalog = catalog;
    }

    @ExceptionHandler(UnknownItem.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorView unknownItem(UnknownItem e) {
        if (isArchived(e)) {
            return new ErrorView(ErrorView.UNKNOWN_ITEM,
                    "item " + e.id().value() + " is in the archive; restore it first");
        }
        return new ErrorView(ErrorView.UNKNOWN_ITEM, "no item with id " + e.id());
    }

    /** A catalogue that cannot change has no archive ({@link ItemCatalog#archived()} then refuses). */
    private boolean isArchived(UnknownItem e) {
        if (e.id() == null) {
            return false;
        }
        try {
            return catalog.archived().stream().anyMatch(item -> item.id().equals(e.id()));
        } catch (UnsupportedOperationException readOnly) {
            return false;
        }
    }

    @ExceptionHandler(IllegalStatusChange.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorView illegalStatusChange(IllegalStatusChange e) {
        return new ErrorView(ErrorView.ILLEGAL_STATUS_CHANGE, e.getMessage());
    }

    @ExceptionHandler(DuplicateItem.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorView duplicateItem(DuplicateItem e) {
        return new ErrorView(CollectionsController.DUPLICATE_NAME,
                "no free id was found for the new item (" + e.id() + " and the next ones were taken); send it again");
    }

    @ExceptionHandler(AvatarController.ImpossibleOutfit.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorView impossibleOutfit(AvatarController.ImpossibleOutfit e) {
        return new ErrorView(ErrorView.IMPOSSIBLE_OUTFIT, e.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView unreadable(HttpMessageNotReadableException e, HttpServletRequest request) {
        if (request.getRequestURI().startsWith("/avatar/")) {
            return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"measurements\": {\"height\": 1650,"
                    + " ...}, \"items\": [{\"id\": \"white-shirt\", \"size\": {\"chest\": 960}}]} with whole millimetres");
        }
        if (request.getRequestURI().startsWith("/outfits/")) {
            return new ErrorView(ErrorView.BAD_REQUEST,
                    "the body must be JSON like {\"items\": [\"white-shirt\", \"navy-trousers\"]}");
        }
        if (request.getRequestURI().startsWith("/cards/")) {
            return new ErrorView(ErrorView.BAD_REQUEST, "the body must be JSON like {\"answer\": \"type: top\\ncolour:"
                    + " blue\\n...\"} with the model's answer as one string");
        }
        return new ErrorView(ErrorView.BAD_REQUEST,
                "the body must be JSON like {\"status\": \"IN_WASH\"} with one of " + names(ItemStatus.class));
    }

    @ExceptionHandler(StatusController.BadRequest.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badRequest(StatusController.BadRequest e) {
        return new ErrorView(ErrorView.BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorView badParameter(MethodArgumentTypeMismatchException e) {
        Class<?> type = e.getRequiredType();
        String message = type != null && type.isEnum()
                ? "the parameter " + e.getName() + " must be one of " + constantNames(type)
                : "the parameter " + e.getName() + " is not valid";
        return new ErrorView(ErrorView.BAD_REQUEST, message, List.of(e.getName()));
    }

    /** An enum's constant names in declaration order, joined with {@code ", "} — the one place such lists are built. */
    static String names(Class<? extends Enum<?>> type) {
        return constantNames(type);
    }

    private static String constantNames(Class<?> enumType) {
        return Arrays.stream(enumType.getEnumConstants()).map(c -> ((Enum<?>) c).name())
                .collect(Collectors.joining(", "));
    }

    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ErrorView> unreadableParameters(InvalidParameterException e, HttpServletRequest request) {
        int code = e.getErrorCode();
        HttpStatus status = code >= 400 && code < 500 && HttpStatus.resolve(code) != null
                ? HttpStatus.valueOf(code)
                : HttpStatus.BAD_REQUEST;
        String message;
        if (status == HttpStatus.CONTENT_TOO_LARGE) {
            message = "the body is too large";
        } else if (status == HttpStatus.BAD_REQUEST && !isFormBody(request)) {
            message = "the query string must be percent-encoded UTF-8 (for example q=%D1%88%D0%B0%D1%80%D1%84)";
        } else {
            message = "the request parameters could not be read";
        }
        return new ResponseEntity<>(new ErrorView(ErrorView.BAD_REQUEST, message), status);
    }

    private static boolean isFormBody(HttpServletRequest request) {
        String type = request.getContentType();
        return type != null && type.toLowerCase(Locale.ROOT).startsWith("application/x-www-form-urlencoded");
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    @ResponseStatus(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
    public ErrorView unsupportedMediaType(HttpMediaTypeNotSupportedException e) {
        return new ErrorView(ErrorView.BAD_REQUEST, "the body must be application/json");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorView noSuchPath(NoResourceFoundException e, HttpServletRequest request) {
        return new ErrorView(ErrorView.NOT_FOUND, "there is nothing at " + request.getRequestURI());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorView> wrongMethod(HttpRequestMethodNotSupportedException e,
            HttpServletRequest request) {
        HttpHeaders headers = new HttpHeaders();
        if (e.getSupportedHttpMethods() != null) {
            headers.setAllow(e.getSupportedHttpMethods());
        }
        String allowed = e.getSupportedMethods() == null
                ? ""
                : " (it takes " + String.join(", ", e.getSupportedMethods()) + ")";
        return new ResponseEntity<>(new ErrorView(ErrorView.METHOD_NOT_ALLOWED,
                request.getRequestURI() + " does not take " + e.getMethod() + allowed),
                headers, HttpStatus.METHOD_NOT_ALLOWED);
    }

    /**
     * Runs before the {@code @ExceptionHandler} methods and fixes the error's content type to
     * {@code application/json}: Spring then writes the {@code ErrorView} without negotiating against the request's
     * {@code Accept}, which would fail ("Failure in @ExceptionHandler") for {@code text/plain} and leave a 500. A
     * failed negotiation of a successful answer (a 406) is left as it was.
     */
    @Component
    @Order(Ordered.HIGHEST_PRECEDENCE)
    static class JsonErrors implements HandlerExceptionResolver {

        @Override
        public ModelAndView resolveException(HttpServletRequest request, HttpServletResponse response,
                Object handler, Exception ex) {
            if (!(ex instanceof HttpMediaTypeNotAcceptableException) && !response.isCommitted()) {
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            }
            return null;
        }
    }

    /**
     * Puts {@link ContainerErrorValve} in place of the container's own error report on the host, after Spring
     * Boot's customizer has added its {@link ErrorReportValve} (this one runs last).
     */
    @Component
    @Order(Ordered.LOWEST_PRECEDENCE)
    static class ContainerErrors implements WebServerFactoryCustomizer<TomcatServletWebServerFactory> {

        @Override
        public void customize(TomcatServletWebServerFactory factory) {
            factory.addContextCustomizers(context -> {
                Host host = (Host) context.getParent();
                for (Valve valve : host.getPipeline().getValves()) {
                    if (valve instanceof ErrorReportValve && !(valve instanceof ContainerErrorValve)) {
                        host.getPipeline().removeValve(valve);
                    }
                }
                host.getPipeline().addValve(new ContainerErrorValve());
                if (host instanceof StandardHost standard) {
                    // the host adds a valve of this class on start only when its pipeline has none
                    standard.setErrorReportValveClass(ContainerErrorValve.class.getName());
                }
            });
        }
    }

    /**
     * The container's error report: a bodiless 400 (a request refused before Spring sees it, such as
     * {@code /items/%2F}) is written as the contract's {@code Error} with code {@code BAD_REQUEST}; any other
     * status is left to the container's own report.
     */
    public static class ContainerErrorValve extends ErrorReportValve {

        static final String BODY = "{\"code\":\"" + ErrorView.BAD_REQUEST + "\",\"message\":"
                + "\"the server could not read the request path (an encoded slash, backslash or NUL,"
                + " or bytes that are not UTF-8, cannot be part of an id)\"}";

        public ContainerErrorValve() {
            setShowReport(false);
            setShowServerInfo(false);
        }

        @Override
        protected void report(Request request, Response response, Throwable throwable) {
            if (response.getStatus() != HttpStatus.BAD_REQUEST.value() || response.getContentWritten() > 0) {
                super.report(request, response, throwable);
                return;
            }
            if (!response.setErrorReported()) {
                return;
            }
            AtomicBoolean ioAllowed = new AtomicBoolean(true);
            response.getCoyoteResponse().action(ActionCode.IS_IO_ALLOWED, ioAllowed);
            if (!ioAllowed.get()) {
                return;
            }
            try {
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                PrintWriter writer = response.getReporter();
                if (writer != null) {
                    writer.write(BODY);
                    response.finishResponse();
                }
            } catch (IOException | IllegalStateException e) {
                // the connection is gone or the response cannot take a body; nothing more to say
            }
        }
    }
}
