package com.aydog4nn.library.validation;

import com.aydog4nn.library.dto.book.BookUpdateRequest;
import com.aydog4nn.library.exception.ApiException;
import jakarta.validation.Validator;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class BookUpdateValidator {
    private final Validator validator;

    public BookUpdateValidator(Validator validator) {
        this.validator = validator;
    }

    public void validate(BookUpdateRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        validateFields(request, errors);
        validatePublishYear(request.publishYear(), errors);
        rejectInvalidForm(errors);
    }

    private void validateFields(BookUpdateRequest request, Map<String, String> errors) {
        validator.validate(request).forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage()));
    }

    private void validatePublishYear(Integer year, Map<String, String> errors) {
        if (year != null && year > Year.now().getValue()) {
            errors.put("publishYear", "Yayın yılı içinde bulunduğumuz yıldan büyük olamaz.");
        }
    }

    private void rejectInvalidForm(Map<String, String> errors) {
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Formdaki alanları kontrol edin.", errors);
        }
    }
}
