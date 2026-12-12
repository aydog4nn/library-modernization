package com.aydog4nn.library.dto.author;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthorWriteRequest(
        @NotBlank(message = "Yazar adı zorunlu.")
        @Size(max = 50, message = "Yazar adı en fazla 50 karakter olabilir.") String firstName,
        @NotBlank(message = "Yazar soyadı zorunlu.")
        @Size(max = 50, message = "Yazar soyadı en fazla 50 karakter olabilir.") String lastName,
        @Size(max = 1000, message = "Biyografi en fazla 1000 karakter olabilir.") String biography
) { }
