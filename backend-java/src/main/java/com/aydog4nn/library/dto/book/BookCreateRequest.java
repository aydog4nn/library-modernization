package com.aydog4nn.library.dto.book;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BookCreateRequest(
        @NotBlank(message = "Kitap başlığı zorunlu.") String title,
        @NotNull(message = "Yayın yılı zorunlu.")
        @Min(value = 1800, message = "Yayın yılı en az 1800 olmalı.") Integer publishYear,
        @Positive(message = "Geçerli bir yazar seçin.") Integer authorId,
        @Positive(message = "Geçerli bir kategori seçin.") Integer categoryId,
        String newAuthorFirstName,
        String newAuthorLastName,
        String newCategoryName,
        String description
) {
}
