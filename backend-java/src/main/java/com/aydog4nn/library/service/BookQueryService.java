package com.aydog4nn.library.service;

import com.aydog4nn.library.dto.book.BookDetailResponse;
import com.aydog4nn.library.dto.book.BookPageResponse;
import com.aydog4nn.library.dto.book.BookSearchRequest;

public interface BookQueryService {
    BookPageResponse search(BookSearchRequest request);
    BookDetailResponse getById(Integer id);
}
