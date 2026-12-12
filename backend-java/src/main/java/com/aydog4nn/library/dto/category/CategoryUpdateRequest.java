package com.aydog4nn.library.dto.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(
        @NotBlank(message = "Kategori adı zorunlu.")
        @Size(max = 100, message = "Kategori adı en fazla 100 karakter olabilir.") String name
) { }
