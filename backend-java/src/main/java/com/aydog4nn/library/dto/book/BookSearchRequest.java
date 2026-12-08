package com.aydog4nn.library.dto.book;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;

public record BookSearchRequest(
        String searchTerm,
        @Positive(message = "Kategori kimliği pozitif olmalı.") Integer categoryId,
        @Positive(message = "Yazar kimliği pozitif olmalı.") Integer authorId,
        @Positive(message = "Yayın yılı pozitif olmalı.") Integer publishYear,
        @Min(value = 1, message = "Sayfa numarası en az 1 olmalı.") Integer page,
        @Min(value = 1, message = "Sayfa boyutu en az 1 olmalı.")
        @Max(value = 100, message = "Sayfa boyutu en fazla 100 olabilir.") Integer pageSize
) {
    public BookSearchRequest {
        searchTerm = searchTerm == null || searchTerm.isBlank() ? null : searchTerm.strip();
        page = page == null ? 1 : page;
        pageSize = pageSize == null ? 12 : pageSize;
    }
}
