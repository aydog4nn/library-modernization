package com.aydog4nn.library.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.validation.BindException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.LinkedHashMap;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ProblemDetail handleApi(ApiException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(exception.getStatus(), exception.getMessage());
        if (!exception.getErrors().isEmpty()) {
            problem.setProperty("errors", exception.getErrors());
        }
        return problem;
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail handleSize() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, "Yüklenen dosya en fazla 5 MiB, toplam istek en fazla 6 MiB olabilir.");
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestPartException.class})
    ProblemDetail handleInvalidBody() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "İşlem bilgilerini geçerli JSON olarak gönderin.");
    }

    @ExceptionHandler(BindException.class)
    ProblemDetail handleBinding(BindException exception) {
        var errors = new LinkedHashMap<String, String>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), "Geçerli bir değer girin."));
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "Arama parametrelerini kontrol edin.");
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleTypeMismatch() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Kimlik ve sayfa alanları sayı olmalı.");
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    ProblemDetail handleDatabase(RuntimeException exception) {
        log.error("Veritabanı işlemi tamamlanamadı", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "İşlem tamamlanamadı. Lütfen tekrar deneyin.");
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    ProblemDetail handleConcurrentWrite(ConcurrencyFailureException exception) {
        log.warn("Eş zamanlı kitap işlemi geri alındı", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Aynı anda başka bir işlem yapıldı. Lütfen tekrar deneyin.");
    }
}
