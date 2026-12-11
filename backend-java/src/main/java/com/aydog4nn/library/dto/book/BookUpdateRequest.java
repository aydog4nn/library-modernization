package com.aydog4nn.library.dto.book;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record BookUpdateRequest(
        @NotBlank(message = "Kitap başlığı zorunlu.") String title,
        @NotNull(message = "Yayın yılı zorunlu.")
        @Min(value = 1800, message = "Yayın yılı en az 1800 olmalı.") Integer publishYear,
        @NotNull(message = "Yazar seçimi zorunlu.")
        @Positive(message = "Geçerli bir yazar seçin.") Integer authorId,
        @NotNull(message = "Kategori seçimi zorunlu.")
        @Positive(message = "Geçerli bir kategori seçin.") Integer categoryId,
        String description
) {
}
