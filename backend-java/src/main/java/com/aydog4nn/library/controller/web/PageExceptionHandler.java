package com.aydog4nn.library.controller.web;

import com.aydog4nn.library.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/** HTML sayfaları HTML hata gösterir; /api sözleşmesi ProblemDetail olarak kalır. */
@ControllerAdvice(assignableTypes = {LibraryPageController.class, LibraryFormController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PageExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(PageExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ModelAndView handleApi(ApiException exception) {
        return error(exception.getStatus(), exception.getMessage());
    }

    @ExceptionHandler({BindException.class, MethodArgumentTypeMismatchException.class})
    ModelAndView handleInput(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "Filtre ve sayfa alanlarını kontrol edip yeniden deneyin.");
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ModelAndView handleDatabase(RuntimeException exception) {
        log.error("Kütüphane ekranı yüklenemedi", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Kütüphaneye şu an ulaşılamıyor. Lütfen yeniden deneyin.");
    }

    private ModelAndView error(HttpStatus status, String message) {
        var view = new ModelAndView("library/error");
        view.setStatus(status);
        view.addObject("status", status.value());
        view.addObject("message", message);
        view.addObject("section", "");
        return view;
    }
}
