package com.aydog4nn.library.book.validation;

import com.aydog4nn.library.book.dto.BookCreateRequest;
import com.aydog4nn.library.common.ApiException;
import jakarta.validation.Validator;
import java.time.Year;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class BookCreateValidator {
    private final Validator validator;

    public BookCreateValidator(Validator validator) {
        this.validator = validator;
    }

    public void validate(BookCreateRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        validator.validate(request).forEach(v -> errors.put(v.getPropertyPath().toString(), v.getMessage()));
        if (request.publishYear() != null && request.publishYear() > Year.now().getValue()) {
            errors.put("publishYear", "Yayın yılı içinde bulunduğumuz yıldan büyük olamaz.");
        }

        boolean newAuthor = StringUtils.hasText(request.newAuthorFirstName())
                || StringUtils.hasText(request.newAuthorLastName());
        if (request.authorId() != null && newAuthor) {
            errors.put("authorId", "Mevcut yazar veya yeni yazar seçeneklerinden birini kullanın.");
        } else if (request.authorId() == null) {
            if (!StringUtils.hasText(request.newAuthorFirstName())) {
                errors.put("newAuthorFirstName", "Yazar seçin veya yeni yazarın adını girin.");
            }
            if (!StringUtils.hasText(request.newAuthorLastName())) {
                errors.put("newAuthorLastName", "Yeni yazarın soyadı zorunlu.");
            }
        }

        boolean newCategory = StringUtils.hasText(request.newCategoryName());
        if (request.categoryId() != null && newCategory) {
            errors.put("categoryId", "Mevcut kategori veya yeni kategori seçeneklerinden birini kullanın.");
        } else if (request.categoryId() == null && !newCategory) {
            errors.put("categoryId", "Kategori seçin veya yeni kategori adını girin.");
        }
        if (!errors.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Formdaki alanları kontrol edin.", errors);
        }
    }
}
