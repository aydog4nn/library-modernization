package com.aydog4nn.library.dto.book;

import java.util.List;

public record BookPageResponse(
        List<BookListResponse> items,
        int page,
        int pageSize,
        long totalElements,
        int totalPages
) {
    public BookPageResponse {
        items = List.copyOf(items);
    }
}
