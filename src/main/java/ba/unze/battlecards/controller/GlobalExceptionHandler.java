package ba.unze.battlecards.controller;

import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ResponseStatusException.class)
    public ModelAndView status(ResponseStatusException exception) {
        return error(exception.getStatusCode(), exception.getStatusCode().value() == 404
            ? "The requested item could not be found." : "We couldn't complete your request.");
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
        ConstraintViolationException.class, HandlerMethodValidationException.class})
    public ModelAndView invalidRequest(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "Check your input and try again.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ModelAndView conflict(DataIntegrityViolationException exception) {
        return error(HttpStatus.CONFLICT, "This change conflicts with existing data.");
    }

    private ModelAndView error(HttpStatusCode status, String message) {
        var view = new ModelAndView("error");
        view.setStatus(status);
        view.addObject("status", status.value());
        view.addObject("errorMessage", message);
        return view;
    }
}
