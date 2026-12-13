package com.aydog4nn.library.validation;

import com.aydog4nn.library.dto.book.BookCreateRequest;
import com.aydog4nn.library.exception.ApiException;
import jakarta.validation.Validator;
import java.time.Year;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class BookCreateValidator {
    private final Validator validator;
    private final Clock clock;

    public BookCreateValidator(Validator validator, Clock clock) {
        this.validator = validator;
        this.clock = clock;
    }

    public void validate(BookCreateRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        validateFields(request, errors);
        validatePublishYear(request.publishYear(), errors);
        validateAuthorSelection(request, errors);
        validateCategorySelection(request, errors);
        rejectInvalidForm(errors);
    }

    private void validateFields(BookCreateRequest request, Map<String, String> errors) {
        validator.validate(request).forEach(violation ->
                errors.put(violation.getPropertyPath().toString(), violation.getMessage()));
    }

    private void validatePublishYear(Integer year, Map<String, String> errors) {
        if (year != null && year > Year.now(clock).getValue()) {
            errors.put("publishYear", "Yayın yılı içinde bulunduğumuz yıldan büyük olamaz.");
        }
    }

    private void validateAuthorSelection(BookCreateRequest request, Map<String, String> errors) {
        boolean newAuthor = StringUtils.hasText(request.newAuthorFirstName())
                || StringUtils.hasText(request.newAuthorLastName());
        if (request.authorId() != null && newAuthor) {
            errors.put("authorId", "Mevcut yazar veya yeni yazar seçeneklerinden birini kullanın.");
        } else if (request.authorId() == null) {
            validateNewAuthor(request, errors);
        }
    }

    private void validateNewAuthor(BookCreateRequest request, Map<String, String> errors) {
        if (!StringUtils.hasText(request.newAuthorFirstName())) {
            errors.put("newAuthorFirstName", "Yazar seçin veya yeni yazarın adını girin.");
        }
        if (!StringUtils.hasText(request.newAuthorLastName())) {
            errors.put("newAuthorLastName", "Yeni yazarın soyadı zorunlu.");
        }
    }

    private void validateCategorySelection(BookCreateRequest request, Map<String, String> errors) {
        boolean newCategory = StringUtils.hasText(request.newCategoryName());
        if (request.categoryId() != null && newCategory) {
            errors.put("categoryId", "Mevcut kategori veya yeni kategori seçeneklerinden birini kullanın.");
        } else if (request.categoryId() == null && !newCategory) {
            errors.put("categoryId", "Kategori seçin veya yeni kategori adını girin.");
        }
    }

    private void rejectInvalidForm(Map<String, String> errors) {
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Formdaki alanları kontrol edin.", errors);
        }
    }
}
