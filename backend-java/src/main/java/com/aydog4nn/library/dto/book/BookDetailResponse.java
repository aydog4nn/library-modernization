package com.aydog4nn.library.dto.book;

import java.time.LocalDateTime;
import java.util.List;

public record BookDetailResponse(
        Integer id,
        String title,
        int publishYear,
        String description,
        String coverImagePath,
        LocalDateTime createDate,
        AuthorSummary author,
        CategorySummary category,
        List<BookListResponse> relatedBooks
) {
    public BookDetailResponse {
        relatedBooks = List.copyOf(relatedBooks);
    }

    public record AuthorSummary(Integer id, String firstName, String lastName) { }
    public record CategorySummary(Integer id, String name) { }
}
