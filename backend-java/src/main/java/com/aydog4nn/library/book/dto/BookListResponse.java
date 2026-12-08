package com.aydog4nn.library.book.dto;

import java.time.LocalDateTime;

public record BookListResponse(
        Integer id,
        String title,
        int publishYear,
        String shortDescription,
        String coverImagePath,
        String categoryName,
        String authorFullName,
        Integer authorId,
        LocalDateTime createDate
) {
}
